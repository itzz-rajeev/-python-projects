"""Database operations for tasks.

Every query filters by owner_id, so a user can only ever see or change
their own tasks. Another user's task is reported as 404 (not 403), so the
API doesn't even reveal that it exists.
"""

from sqlalchemy import Select, case, func, or_, select
from sqlalchemy.orm import Session

from app.exceptions import NotFoundError
from app.models import Task, TaskPriority, TaskStatus
from app.schemas import TaskCreate, TaskReplace, TaskSort, TaskUpdate

# Sorting by the text value would give high < low < medium (alphabetical).
# CASE maps each priority to a number:  CASE priority WHEN 'high' THEN 0 ...
# .value passes the plain string ("high"); some database drivers would
# otherwise send an Enum member by its NAME ("HIGH") and nothing would match.
_PRIORITY_RANK = case(
    {TaskPriority.HIGH.value: 0, TaskPriority.MEDIUM.value: 1, TaskPriority.LOW.value: 2},
    value=Task.priority,
)

_ORDERINGS = {
    TaskSort.NEWEST: (Task.created_at.desc(), Task.id.desc()),
    TaskSort.OLDEST: (Task.created_at.asc(), Task.id.asc()),
    # `due_date IS NULL` is false (0) for dated tasks, so they come first.
    TaskSort.DUE_DATE: (Task.due_date.is_(None), Task.due_date.asc(), Task.id.asc()),
    TaskSort.PRIORITY: (_PRIORITY_RANK, Task.id.asc()),
}


def list_tasks(
    db: Session,
    owner_id: int,
    *,  # everything after * must be passed by name: list_tasks(db, 1, limit=5)
    status: TaskStatus | None = None,
    priority: TaskPriority | None = None,
    search: str | None = None,
    sort: TaskSort = TaskSort.NEWEST,
    limit: int = 20,
    offset: int = 0,
) -> tuple[list[Task], int]:
    """Return one page of matching tasks and the total number of matches."""
    query: Select[tuple[Task]] = select(Task).where(Task.owner_id == owner_id)
    # Each filter is added only if the client asked for it.
    if status is not None:
        query = query.where(Task.status == status)
    if priority is not None:
        query = query.where(Task.priority == priority)
    if search:
        pattern = f"%{search}%"  # still sent as a parameter, not pasted into SQL
        query = query.where(
            or_(Task.title.ilike(pattern), Task.description.ilike(pattern))
        )

    # SELECT count(*) FROM (<the filtered query>)  -> total before paging
    total = db.scalar(select(func.count()).select_from(query.subquery())) or 0

    page_query = query.order_by(*_ORDERINGS[sort]).limit(limit).offset(offset)
    items = list(db.scalars(page_query).all())
    return items, total


def get_task(db: Session, owner_id: int, task_id: int) -> Task:
    statement = select(Task).where(Task.id == task_id, Task.owner_id == owner_id)
    task = db.scalar(statement)
    if task is None:
        raise NotFoundError(f"Task {task_id} not found.")
    return task


def create_task(db: Session, owner_id: int, data: TaskCreate) -> Task:
    # model_dump() -> dict; ** unpacks it into keyword arguments.
    task = Task(**data.model_dump(), owner_id=owner_id)
    db.add(task)
    db.commit()
    db.refresh(task)
    return task


def replace_task(db: Session, task: Task, data: TaskReplace) -> Task:
    """PUT: overwrite every field (missing optional fields get their defaults)."""
    for field, value in data.model_dump().items():
        setattr(task, field, value)  # setattr(obj, "title", v) == obj.title = v
    db.commit()
    db.refresh(task)
    return task


def update_task(db: Session, task: Task, data: TaskUpdate) -> Task:
    """PATCH: change only the fields the client actually sent."""
    changes = data.model_dump(exclude_unset=True)
    for field, value in changes.items():
        setattr(task, field, value)
    if changes:
        db.commit()
        db.refresh(task)
    return task


def delete_task(db: Session, task: Task) -> None:
    db.delete(task)
    db.commit()
