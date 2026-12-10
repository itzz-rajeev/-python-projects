"""Registration, login and the current-user endpoint."""

from collections.abc import Callable
from datetime import timedelta

from fastapi.testclient import TestClient
from sqlalchemy import select
from sqlalchemy.orm import Session, sessionmaker

from app.config import get_settings
from app.models import User
from app.security import create_access_token


def test_register_returns_user_without_password(client: TestClient) -> None:
    response = client.post(
        "/auth/register",
        json={"email": "Alice@Example.com", "password": "long-enough", "full_name": "Alice"},
    )
    assert response.status_code == 201
    body = response.json()
    assert body["email"] == "alice@example.com"  # normalized to lowercase
    assert body["full_name"] == "Alice"
    assert body["is_active"] is True
    assert "password" not in body
    assert "hashed_password" not in body


def test_password_is_stored_hashed(
    register: Callable, session_factory: sessionmaker[Session]
) -> None:
    register("alice@example.com", "plain-text-password")
    with session_factory() as db:
        user = db.scalar(select(User).where(User.email == "alice@example.com"))
    assert user is not None
    assert user.hashed_password != "plain-text-password"
    assert user.hashed_password.startswith("$argon2")


def test_duplicate_email_is_conflict(client: TestClient, register: Callable) -> None:
    register("alice@example.com")
    response = client.post(
        "/auth/register", json={"email": "ALICE@example.com", "password": "another-one"}
    )
    assert response.status_code == 409
    assert response.json() == {"detail": "Email is already registered."}


def test_register_validation_errors(client: TestClient) -> None:
    bad_email = client.post("/auth/register", json={"email": "nope", "password": "12345678"})
    short_password = client.post(
        "/auth/register", json={"email": "a@example.com", "password": "short"}
    )
    missing_field = client.post("/auth/register", json={"email": "a@example.com"})
    assert bad_email.status_code == 422
    assert short_password.status_code == 422
    assert missing_field.status_code == 422


def test_login_returns_bearer_token(client: TestClient, register: Callable) -> None:
    register("alice@example.com", "correct-password")
    response = client.post(
        "/auth/token", data={"username": "alice@example.com", "password": "correct-password"}
    )
    assert response.status_code == 200
    body = response.json()
    assert body["token_type"] == "bearer"
    assert body["access_token"].count(".") == 2  # header.payload.signature


def test_wrong_password_and_unknown_email_look_identical(
    client: TestClient, register: Callable
) -> None:
    register("alice@example.com", "correct-password")
    wrong_password = client.post(
        "/auth/token", data={"username": "alice@example.com", "password": "bad-password"}
    )
    unknown_email = client.post(
        "/auth/token", data={"username": "nobody@example.com", "password": "bad-password"}
    )
    assert wrong_password.status_code == unknown_email.status_code == 401
    assert wrong_password.json() == unknown_email.json()
    assert wrong_password.headers["WWW-Authenticate"] == "Bearer"


def test_me_returns_current_user(client: TestClient, auth_headers: dict) -> None:
    response = client.get("/users/me", headers=auth_headers)
    assert response.status_code == 200
    assert response.json()["email"] == "alice@example.com"


def test_me_without_token_is_401(client: TestClient) -> None:
    response = client.get("/users/me")
    assert response.status_code == 401


def test_me_with_garbage_token_is_401(client: TestClient) -> None:
    response = client.get("/users/me", headers={"Authorization": "Bearer not.a.jwt"})
    assert response.status_code == 401


def test_me_with_expired_token_is_401(client: TestClient, register: Callable) -> None:
    user = register("alice@example.com")
    token = create_access_token(
        str(user["id"]), get_settings(), expires_delta=timedelta(minutes=-1)
    )
    response = client.get("/users/me", headers={"Authorization": f"Bearer {token}"})
    assert response.status_code == 401
    assert response.json()["detail"] == "Token has expired."


def test_token_for_deleted_user_is_401(client: TestClient) -> None:
    token = create_access_token("999", get_settings())
    response = client.get("/users/me", headers={"Authorization": f"Bearer {token}"})
    assert response.status_code == 401


def test_disabled_user_is_403(
    client: TestClient, auth_headers: dict, session_factory: sessionmaker[Session]
) -> None:
    with session_factory() as db:
        user = db.scalar(select(User).where(User.email == "alice@example.com"))
        assert user is not None
        user.is_active = False
        db.commit()
    response = client.get("/users/me", headers=auth_headers)
    assert response.status_code == 403
