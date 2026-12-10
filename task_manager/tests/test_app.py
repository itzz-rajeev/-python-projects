"""App-level behaviour: health check, middleware, error handling, docs."""

from fastapi.testclient import TestClient

from app.main import create_app


def test_health(client: TestClient) -> None:
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_middleware_adds_request_id_and_timing(client: TestClient) -> None:
    response = client.get("/health")
    assert len(response.headers["X-Request-ID"]) == 32  # uuid4().hex
    assert float(response.headers["X-Process-Time-Ms"]) >= 0


def test_middleware_reuses_safe_client_request_id(client: TestClient) -> None:
    response = client.get("/health", headers={"X-Request-ID": "my-trace-123"})
    assert response.headers["X-Request-ID"] == "my-trace-123"


def test_middleware_replaces_unsafe_client_request_id(client: TestClient) -> None:
    response = client.get("/health", headers={"X-Request-ID": "bad id\twith spaces"})
    assert response.headers["X-Request-ID"] != "bad id\twith spaces"


def test_unhandled_error_returns_generic_500() -> None:
    app = create_app()

    @app.get("/boom")
    def boom() -> None:
        raise RuntimeError("secret internal detail")

    # raise_server_exceptions=False: behave like a real server, return the 500.
    with TestClient(app, raise_server_exceptions=False) as client:
        response = client.get("/boom")
    assert response.status_code == 500
    assert response.json() == {"detail": "Internal server error."}
    assert "secret" not in response.text


def test_openapi_docs_describe_the_api(client: TestClient) -> None:
    assert client.get("/docs").status_code == 200
    schema = client.get("/openapi.json").json()
    assert {"/auth/register", "/auth/token", "/users/me", "/tasks", "/tasks/{task_id}"} <= set(
        schema["paths"]
    )
    assert set(schema["paths"]["/tasks/{task_id}"]) == {"get", "put", "patch", "delete"}
    # The "Authorize" button in Swagger comes from this security scheme:
    assert schema["components"]["securitySchemes"]["OAuth2PasswordBearer"]["type"] == "oauth2"


def test_root_redirects_to_docs(client: TestClient) -> None:
    response = client.get("/", follow_redirects=False)
    assert response.status_code == 307
    assert response.headers["location"] == "/docs"
