"""Task CRUD endpoints. Every endpoint requires a logged-in user.

    Method  Path               Meaning                         Success
    GET     /tasks             list (filter, search, page)     200
    POST    /tasks             create                          201
    GET     /tasks/{task_id}   read one                        200
    PUT     /tasks/{task_id}   replace all fields              200
    PATCH   /tasks/{task_id}   change some fields              200
    DELETE  /tasks/{task_id}   delete                          204 (no body)

Where FastAPI reads each parameter from:
    in the path "{task_id}"           -> PATH parameter
    simple type, not in the path      -> QUERY parameter  (?status=done)
    Pydantic model                    -> request BODY (JSON)
    Depends(...)                      -> dependency injection
"""

from typing import Annotated

from fastapi import APIRouter, Query, status

from app.crud import tasks as tasks_crud
from app.dependencies import CurrentUser, DbSession, OwnedTask
from app.models import Task, TaskPriority, TaskStatus
from app.schemas import (
    TaskCreate,
    TaskPage,
    TaskRead,
    TaskReplace,
    TaskSort,
    TaskUpdate,
)

router = APIRouter(prefix="/tasks", tags=["tasks"])


@router.get("", response_model=TaskPage, summary="List your tasks")
def list_tasks(
    user: CurrentUser,
    db: DbSession,
    # Query parameters, all optional. Query(...) adds validation and docs.
    # Example: GET /tasks?status=todo&priority=high&search=milk&limit=10&offset=0
    task_status: Annotated[
        TaskStatus | None, Query(alias="status", description="Filter by status.")
    ] = None,
    priority: Annotated[TaskPriority | None, Query(description="Filter by priority.")] = None,
    search: Annotated[
        str | None,
        Query(min_length=1, max_length=100, description="Text in title or description."),
    ] = None,
    sort: TaskSort = TaskSort.NEWEST,
    limit: Annotated[int, Query(ge=1, le=100, description="Page size.")] = 20,
    offset: Annotated[int, Query(ge=0, description="Tasks to skip.")] = 0,
) -> TaskPage:
    # (The Python name is task_status because `status` is the imported module.)
    items, total = tasks_crud.list_tasks(
        db,
        user.id,
        status=task_status,
        priority=priority,
        search=search,
        sort=sort,
        limit=limit,
        offset=offset,
    )
    return TaskPage(
        items=[TaskRead.model_validate(task) for task in items],
        total=total,
        limit=limit,
        offset=offset,
    )


@router.post(
    "",
    response_model=TaskRead,
    status_code=status.HTTP_201_CREATED,
    summary="Create a task",
)
def create_task(data: TaskCreate, user: CurrentUser, db: DbSession) -> Task:
    return tasks_crud.create_task(db, user.id, data)


# OwnedTask (dependencies.py) reads {task_id} from the path, checks the user,
# and loads the task, or answers 404. These endpoints get a ready Task object.
@router.get("/{task_id}", response_model=TaskRead, summary="Get one task")
def read_task(task: OwnedTask) -> Task:
    return task


@router.put("/{task_id}", response_model=TaskRead, summary="Replace a task")
def replace_task(task: OwnedTask, data: TaskReplace, db: DbSession) -> Task:
    return tasks_crud.replace_task(db, task, data)


@router.patch("/{task_id}", response_model=TaskRead, summary="Update some fields")
def update_task(task: OwnedTask, data: TaskUpdate, db: DbSession) -> Task:
    return tasks_crud.update_task(db, task, data)


@router.delete(
    "/{task_id}", status_code=status.HTTP_204_NO_CONTENT, summary="Delete a task"
)
def delete_task(task: OwnedTask, db: DbSession) -> None:
    tasks_crud.delete_task(db, task)
