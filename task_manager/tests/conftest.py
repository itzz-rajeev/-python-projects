"""Shared fixtures: a fresh in-memory database and HTTP client per test.

The trick: app.dependency_overrides[get_db] = <our function>. Every endpoint
that asks for get_db now receives a session on the test database instead.
Nothing in the app code changes. This is why get_db is a dependency.
"""

import os

# Must be set BEFORE importing the app: settings are read at import time.
# Real environment variables beat .env, so your real .env is never used here.
os.environ["JWT_SECRET_KEY"] = "test-secret-key-that-is-long-enough-for-hs256"
os.environ["DATABASE_URL"] = "sqlite://"  # in-memory, throwaway

from collections.abc import Callable, Iterator  # noqa: E402

import pytest  # noqa: E402
from fastapi.testclient import TestClient  # noqa: E402
from sqlalchemy import Engine, create_engine  # noqa: E402
from sqlalchemy.orm import Session, sessionmaker  # noqa: E402
from sqlalchemy.pool import StaticPool  # noqa: E402

from app.database import Base, get_db  # noqa: E402
from app.main import app  # noqa: E402

DEFAULT_PASSWORD = "correct-horse-battery"


@pytest.fixture
def engine() -> Iterator[Engine]:
    # StaticPool: every session shares ONE connection. An in-memory SQLite
    # database lives inside a connection, so a new one would be empty.
    test_engine = create_engine(
        "sqlite://",
        connect_args={"check_same_thread": False},
        poolclass=StaticPool,
    )
    Base.metadata.create_all(test_engine)
    yield test_engine
    test_engine.dispose()


@pytest.fixture
def session_factory(engine: Engine) -> sessionmaker[Session]:
    return sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


@pytest.fixture
def client(session_factory: sessionmaker[Session]) -> Iterator[TestClient]:
    def override_get_db() -> Iterator[Session]:
        db = session_factory()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as test_client:  # `with` runs the lifespan (startup/shutdown)
        yield test_client
    app.dependency_overrides.clear()


# A fixture can return a FUNCTION: tests call it with their own arguments.
@pytest.fixture
def register(client: TestClient) -> Callable[..., dict]:
    def _register(email: str, password: str = DEFAULT_PASSWORD) -> dict:
        response = client.post(
            "/auth/register", json={"email": email, "password": password}
        )
        assert response.status_code == 201, response.text
        return response.json()

    return _register


@pytest.fixture
def login(client: TestClient) -> Callable[..., dict[str, str]]:
    """Log in and return ready-to-use headers: {"Authorization": "Bearer ..."}."""

    def _login(email: str, password: str = DEFAULT_PASSWORD) -> dict[str, str]:
        # OAuth2 login uses FORM data (data=...), not JSON (json=...).
        response = client.post(
            "/auth/token", data={"username": email, "password": password}
        )
        assert response.status_code == 200, response.text
        return {"Authorization": f"Bearer {response.json()['access_token']}"}

    return _login


@pytest.fixture
def auth_headers(register: Callable, login: Callable) -> dict[str, str]:
    register("alice@example.com")
    return login("alice@example.com")


@pytest.fixture
def other_auth_headers(register: Callable, login: Callable) -> dict[str, str]:
    register("bob@example.com")
    return login("bob@example.com")
