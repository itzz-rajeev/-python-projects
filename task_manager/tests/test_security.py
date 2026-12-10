"""Unit tests for password hashing and JWTs (no HTTP, no database)."""

from datetime import timedelta

import jwt
import pytest

from app.config import get_settings
from app.exceptions import AuthenticationError
from app.security import (
    create_access_token,
    decode_access_token,
    hash_password,
    verify_password,
)


def test_hash_is_not_the_password_and_verifies() -> None:
    hashed = hash_password("s3cret-password")
    assert hashed != "s3cret-password"
    assert hashed.startswith("$argon2")
    assert verify_password("s3cret-password", hashed)
    assert not verify_password("wrong-password", hashed)


def test_same_password_gives_different_hashes() -> None:
    # Random salt: identical passwords can't be spotted in the database.
    assert hash_password("same-password") != hash_password("same-password")


def test_token_round_trip() -> None:
    settings = get_settings()
    token = create_access_token("42", settings)
    assert decode_access_token(token, settings) == "42"


def test_expired_token_is_rejected() -> None:
    settings = get_settings()
    token = create_access_token("42", settings, expires_delta=timedelta(seconds=-1))
    with pytest.raises(AuthenticationError, match="expired"):
        decode_access_token(token, settings)


def test_token_signed_with_other_secret_is_rejected() -> None:
    settings = get_settings()
    forged = jwt.encode(
        {"sub": "42", "exp": 9999999999}, "attacker-secret-" * 3, algorithm="HS256"
    )
    with pytest.raises(AuthenticationError):
        decode_access_token(forged, settings)


def test_tampered_token_is_rejected() -> None:
    settings = get_settings()
    token = create_access_token("42", settings)
    header, payload, signature = token.split(".")
    tampered = f"{header}.{payload}x.{signature}"
    with pytest.raises(AuthenticationError):
        decode_access_token(tampered, settings)


def test_alg_none_token_is_rejected() -> None:
    settings = get_settings()
    unsigned = jwt.encode({"sub": "42", "exp": 9999999999}, None, algorithm="none")
    with pytest.raises(AuthenticationError):
        decode_access_token(unsigned, settings)
