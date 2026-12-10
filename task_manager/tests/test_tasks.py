"""Task CRUD, ownership, filtering, sorting and pagination."""

import pytest
from fastapi.testclient import TestClient
from sqlalchemy.orm import Session, sessionmaker

from app.models import Task, User


def create(client: TestClient, headers: dict, **fields: object) -> dict:
    body = {"title": "A task", **fields}
    response = client.post("/tasks", json=body, headers=headers)
    assert response.status_code == 201, response.text
    return response.json()


# ---------- Create / read ----------


def test_create_task_uses_defaults(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers, title="  Buy milk  ")
    assert task["title"] == "Buy milk"  # whitespace stripped
    assert task["status"] == "todo"
    assert task["priority"] == "medium"
    assert task["description"] is None
    assert task["due_date"] is None
    assert isinstance(task["id"], int)


def test_create_task_with_all_fields(client: TestClient, auth_headers: dict) -> None:
    task = create(
        client,
        auth_headers,
        title="Report",
        description="Quarterly numbers",
        status="in_progress",
        priority="high",
        due_date="2026-12-31",
    )
    assert task["status"] == "in_progress"
    assert task["priority"] == "high"
    assert task["due_date"] == "2026-12-31"


@pytest.mark.parametrize(
    "body",
    [
        {},  # title missing
        {"title": ""},
        {"title": "   "},  # only spaces -> empty after stripping
        {"title": "x" * 201},
        {"title": "ok", "status": "finished"},  # not an allowed enum value
        {"title": "ok", "due_date": "31-12-2026"},  # wrong date format
    ],
)
def test_create_task_validation(client: TestClient, auth_headers: dict, body: dict) -> None:
    response = client.post("/tasks", json=body, headers=auth_headers)
    assert response.status_code == 422


def test_tasks_require_authentication(client: TestClient) -> None:
    assert client.get("/tasks").status_code == 401
    assert client.post("/tasks", json={"title": "x"}).status_code == 401


def test_get_task_by_id(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers, title="Find me")
    response = client.get(f"/tasks/{task['id']}", headers=auth_headers)
    assert response.status_code == 200
    assert response.json()["title"] == "Find me"


def test_missing_task_is_404(client: TestClient, auth_headers: dict) -> None:
    response = client.get("/tasks/12345", headers=auth_headers)
    assert response.status_code == 404
    assert response.json() == {"detail": "Task 12345 not found."}


@pytest.mark.parametrize("bad_id", ["0", "-1", "abc"])
def test_invalid_task_id_is_422(client: TestClient, auth_headers: dict, bad_id: str) -> None:
    assert client.get(f"/tasks/{bad_id}", headers=auth_headers).status_code == 422


# ---------- Update / delete ----------


def test_put_replaces_every_field(client: TestClient, auth_headers: dict) -> None:
    task = create(
        client, auth_headers, title="Old", description="old text", priority="high"
    )
    response = client.put(
        f"/tasks/{task['id']}", json={"title": "New"}, headers=auth_headers
    )
    assert response.status_code == 200
    updated = response.json()
    assert updated["title"] == "New"
    assert updated["description"] is None  # not sent -> reset to default
    assert updated["priority"] == "medium"  # not sent -> reset to default


def test_patch_changes_only_sent_fields(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers, title="Keep", description="keep me", priority="high")
    response = client.patch(
        f"/tasks/{task['id']}", json={"status": "done"}, headers=auth_headers
    )
    assert response.status_code == 200
    updated = response.json()
    assert updated["status"] == "done"
    assert updated["title"] == "Keep"
    assert updated["description"] == "keep me"
    assert updated["priority"] == "high"


def test_patch_can_clear_nullable_field(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers, description="remove me", due_date="2026-01-01")
    response = client.patch(
        f"/tasks/{task['id']}",
        json={"description": None, "due_date": None},
        headers=auth_headers,
    )
    assert response.json()["description"] is None
    assert response.json()["due_date"] is None


@pytest.mark.parametrize("field", ["title", "status", "priority"])
def test_patch_rejects_null_for_required_fields(
    client: TestClient, auth_headers: dict, field: str
) -> None:
    task = create(client, auth_headers)
    response = client.patch(f"/tasks/{task['id']}", json={field: None}, headers=auth_headers)
    assert response.status_code == 422


def test_patch_updates_updated_at(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers)
    updated = client.patch(
        f"/tasks/{task['id']}", json={"title": "Changed"}, headers=auth_headers
    ).json()
    assert updated["updated_at"] > task["updated_at"]
    assert updated["created_at"] == task["created_at"]


def test_delete_task(client: TestClient, auth_headers: dict) -> None:
    task = create(client, auth_headers)
    response = client.delete(f"/tasks/{task['id']}", headers=auth_headers)
    assert response.status_code == 204
    assert response.content == b""
    assert client.get(f"/tasks/{task['id']}", headers=auth_headers).status_code == 404


# ---------- Ownership ----------


def test_users_only_see_their_own_tasks(
    client: TestClient, auth_headers: dict, other_auth_headers: dict
) -> None:
    create(client, auth_headers, title="Alice's task")
    create(client, other_auth_headers, title="Bob's task")
    alice_titles = [t["title"] for t in client.get("/tasks", headers=auth_headers).json()["items"]]
    assert alice_titles == ["Alice's task"]


@pytest.mark.parametrize(
    ("method", "body"),
    [("get", None), ("put", {"title": "hacked"}), ("patch", {"title": "hacked"}), ("delete", None)],
)
def test_other_users_task_is_404(
    client: TestClient,
    auth_headers: dict,
    other_auth_headers: dict,
    method: str,
    body: dict | None,
) -> None:
    bobs_task = create(client, other_auth_headers, title="Bob's secret")
    kwargs = {"headers": auth_headers}
    if body is not None:
        kwargs["json"] = body
    response = getattr(client, method)(f"/tasks/{bobs_task['id']}", **kwargs)
    assert response.status_code == 404
    # And Bob's task is untouched:
    still_there = client.get(f"/tasks/{bobs_task['id']}", headers=other_auth_headers)
    assert still_there.json()["title"] == "Bob's secret"


# ---------- Listing: filters, search, sort, pagination ----------


@pytest.fixture
def sample_tasks(client: TestClient, auth_headers: dict) -> None:
    create(client, auth_headers, title="Buy milk", priority="low", due_date="2026-12-20")
    create(client, auth_headers, title="Write report", status="in_progress", priority="high")
    create(
        client,
        auth_headers,
        title="Call bank",
        description="ask about MILK card",
        status="done",
        due_date="2026-12-10",
    )


def titles(response_json: dict) -> list[str]:
    return [task["title"] for task in response_json["items"]]


@pytest.mark.usefixtures("sample_tasks")
def test_list_filters(client: TestClient, auth_headers: dict) -> None:
    def query(params: dict) -> list[str]:
        return titles(client.get("/tasks", params=params, headers=auth_headers).json())

    assert query({"status": "done"}) == ["Call bank"]
    assert query({"priority": "high"}) == ["Write report"]
    # search is case-insensitive and checks title AND description
    assert sorted(query({"search": "milk"})) == ["Buy milk", "Call bank"]
    assert query({"status": "todo", "search": "milk"}) == ["Buy milk"]


@pytest.mark.usefixtures("sample_tasks")
@pytest.mark.parametrize(
    ("sort", "expected"),
    [
        ("newest", ["Call bank", "Write report", "Buy milk"]),
        ("oldest", ["Buy milk", "Write report", "Call bank"]),
        ("priority", ["Write report", "Call bank", "Buy milk"]),  # high, medium, low
        ("due_date", ["Call bank", "Buy milk", "Write report"]),  # no date last
    ],
)
def test_list_sorting(
    client: TestClient, auth_headers: dict, sort: str, expected: list[str]
) -> None:
    response = client.get("/tasks", params={"sort": sort}, headers=auth_headers)
    assert titles(response.json()) == expected


@pytest.mark.usefixtures("sample_tasks")
def test_pagination(client: TestClient, auth_headers: dict) -> None:
    page = client.get(
        "/tasks", params={"sort": "oldest", "limit": 2, "offset": 1}, headers=auth_headers
    ).json()
    assert page["total"] == 3  # all matches, not just this page
    assert page["limit"] == 2
    assert page["offset"] == 1
    assert titles(page) == ["Write report", "Call bank"]


@pytest.mark.parametrize(
    "params",
    [{"limit": 0}, {"limit": 101}, {"offset": -1}, {"sort": "random"}, {"status": "nope"}],
)
def test_invalid_query_params_are_422(
    client: TestClient, auth_headers: dict, params: dict
) -> None:
    assert client.get("/tasks", params=params, headers=auth_headers).status_code == 422


# ---------- Database relationship ----------


def test_deleting_user_deletes_their_tasks(
    client: TestClient, auth_headers: dict, session_factory: sessionmaker[Session]
) -> None:
    create(client, auth_headers, title="one")
    create(client, auth_headers, title="two")
    with session_factory() as db:
        user = db.query(User).one()
        assert [task.title for task in user.tasks] == ["one", "two"]  # relationship
        db.delete(user)
        db.commit()
        assert db.query(Task).count() == 0  # cascade removed them


def test_timestamps_are_utc_with_timezone(client: TestClient, auth_headers: dict) -> None:
    # Same JSON whether the database is SQLite (no timezones) or PostgreSQL.
    task = create(client, auth_headers)
    assert task["created_at"].endswith("Z")
    assert task["updated_at"].endswith("Z")
    me = client.get("/users/me", headers=auth_headers).json()
    assert me["created_at"].endswith("Z")
