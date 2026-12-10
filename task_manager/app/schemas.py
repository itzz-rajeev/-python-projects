"""Pydantic models: the shape of JSON going IN and OUT of the API.

Models (models.py) describe the DATABASE. Schemas describe the API.
Keeping them separate means we can, for example, store `hashed_password`
but never return it, and accept `password` but never store it.

FastAPI uses these classes to:
  - parse and validate request bodies (bad input -> automatic 422 response)
  - filter and serialize responses (`response_model=...`)
  - generate the Swagger docs at /docs

Java comparison: DTOs with Bean Validation (@NotBlank, @Size, @Email).
"""

from datetime import UTC, date, datetime
from enum import StrEnum
from typing import Annotated

from pydantic import (
    AfterValidator,
    BaseModel,
    ConfigDict,
    EmailStr,
    Field,
    field_validator,
)

from app.models import TaskPriority, TaskStatus


def _assume_utc(value: datetime) -> datetime:
    """SQLite forgets timezones; we always store UTC, so put it back."""
    return value if value.tzinfo else value.replace(tzinfo=UTC)


# A reusable "datetime that is always timezone-aware UTC" type.
# Annotated[type, extra rules]: Pydantic runs the validator after parsing.
UtcDatetime = Annotated[datetime, AfterValidator(_assume_utc)]

# ---------- Users and auth ----------


class UserCreate(BaseModel):
    """Body of POST /auth/register."""

    email: EmailStr  # validated as a real email address format
    password: str = Field(min_length=8, max_length=128)
    full_name: str | None = Field(default=None, max_length=100)


class UserRead(BaseModel):
    """What the API returns for a user. Note: no password field at all."""

    # from_attributes=True lets Pydantic read a SQLAlchemy object (user.email)
    # instead of only dicts (user["email"]).
    model_config = ConfigDict(from_attributes=True)

    id: int
    email: EmailStr
    full_name: str | None
    is_active: bool
    created_at: UtcDatetime


class Token(BaseModel):
    """Response of POST /auth/token, in the format OAuth2 clients expect."""

    access_token: str
    token_type: str = "bearer"


# ---------- Tasks ----------


class TaskBase(BaseModel):
    # Strips spaces from every string, so "   " becomes "" and fails min_length.
    model_config = ConfigDict(str_strip_whitespace=True)

    title: str = Field(min_length=1, max_length=200, examples=["Buy groceries"])
    description: str | None = Field(default=None, max_length=2000)
    status: TaskStatus = TaskStatus.TODO
    priority: TaskPriority = TaskPriority.MEDIUM
    due_date: date | None = Field(default=None, examples=["2026-12-31"])


class TaskCreate(TaskBase):
    """Body of POST /tasks."""


class TaskReplace(TaskBase):
    """Body of PUT /tasks/{id}: the FULL new task.

    PUT replaces everything: a field you leave out goes back to its default.
    """


class TaskUpdate(BaseModel):
    """Body of PATCH /tasks/{id}: only the fields you want to change.

    Every field is optional. The CRUD code uses model_dump(exclude_unset=True)
    to tell "not sent" apart from "sent as null".
    """

    model_config = ConfigDict(str_strip_whitespace=True)

    title: str | None = Field(default=None, min_length=1, max_length=200)
    description: str | None = Field(default=None, max_length=2000)
    status: TaskStatus | None = None
    priority: TaskPriority | None = None
    due_date: date | None = None

    # These columns are NOT NULL in the database: "title": null is an error.
    # (Leaving title out entirely is fine; validators only run on sent fields.)
    @field_validator("title", "status", "priority")
    @classmethod
    def reject_explicit_null(cls, value: object) -> object:
        if value is None:
            raise ValueError("may not be null")
        return value


class TaskRead(TaskBase):
    """What the API returns for a task."""

    model_config = ConfigDict(from_attributes=True)

    id: int
    owner_id: int
    created_at: UtcDatetime
    updated_at: UtcDatetime


class TaskPage(BaseModel):
    """A page of tasks plus the info a client needs to fetch the next page."""

    items: list[TaskRead]
    total: int  # total matching tasks, across all pages
    limit: int
    offset: int


class TaskSort(StrEnum):
    """Allowed values of the ?sort= query parameter."""

    NEWEST = "newest"
    OLDEST = "oldest"
    DUE_DATE = "due_date"
    PRIORITY = "priority"
