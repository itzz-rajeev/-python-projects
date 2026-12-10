"""Database tables, defined as Python classes (the ORM layer).

ORM = Object-Relational Mapping: each class is a table, each instance a row,
each attribute a column. SQLAlchemy writes the SQL for you.

Relationship (one-to-many):
    users  1 ──────< *  tasks
    users.id            tasks.owner_id  (FOREIGN KEY -> users.id)

Java comparison: these are JPA @Entity classes.
    Mapped[int] + mapped_column(primary_key=True)  ~  @Id @GeneratedValue
    relationship(back_populates=...)                ~  @OneToMany / @ManyToOne
"""

from datetime import UTC, date, datetime
from enum import StrEnum

from sqlalchemy import Date, DateTime, Enum, ForeignKey, String, Text
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.database import Base


def utc_now() -> datetime:
    """Always store UTC; convert to local time only when displaying."""
    return datetime.now(UTC)


class TaskStatus(StrEnum):
    TODO = "todo"
    IN_PROGRESS = "in_progress"
    DONE = "done"


class TaskPriority(StrEnum):
    LOW = "low"
    MEDIUM = "medium"
    HIGH = "high"


def _enum_column(enum_class: type[StrEnum]) -> Enum:
    # native_enum=False -> stored as VARCHAR (works the same in SQLite and
    # PostgreSQL). values_callable -> store "todo", not the member name "TODO".
    return Enum(
        enum_class,
        native_enum=False,
        length=20,
        values_callable=lambda members: [member.value for member in members],
    )


class User(Base):
    __tablename__ = "users"

    id: Mapped[int] = mapped_column(primary_key=True)
    # unique=True creates a UNIQUE constraint; index=True speeds up login lookups.
    email: Mapped[str] = mapped_column(String(320), unique=True, index=True)
    # `str | None` in Mapped[...] makes the column NULLable.
    full_name: Mapped[str | None] = mapped_column(String(100))
    # NEVER store the password itself, only its hash (see security.py).
    hashed_password: Mapped[str] = mapped_column(String(255))
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)

    # Not a column: a Python-side link. user.tasks -> list of Task objects.
    # cascade="all, delete-orphan": deleting a user deletes their tasks.
    tasks: Mapped[list["Task"]] = relationship(
        back_populates="owner", cascade="all, delete-orphan"
    )

    def __repr__(self) -> str:  # never include hashed_password in logs
        return f"User(id={self.id}, email={self.email!r})"


class Task(Base):
    __tablename__ = "tasks"

    id: Mapped[int] = mapped_column(primary_key=True)
    title: Mapped[str] = mapped_column(String(200))
    description: Mapped[str | None] = mapped_column(Text)
    status: Mapped[TaskStatus] = mapped_column(
        _enum_column(TaskStatus), default=TaskStatus.TODO, index=True
    )
    priority: Mapped[TaskPriority] = mapped_column(
        _enum_column(TaskPriority), default=TaskPriority.MEDIUM
    )
    due_date: Mapped[date | None] = mapped_column(Date)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    # onupdate: SQLAlchemy sets this automatically on every UPDATE.
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), default=utc_now, onupdate=utc_now
    )

    # ondelete="CASCADE": the DATABASE also deletes tasks if a user row is
    # deleted with raw SQL (the ORM cascade above only covers ORM deletes).
    owner_id: Mapped[int] = mapped_column(
        ForeignKey("users.id", ondelete="CASCADE"), index=True
    )
    owner: Mapped[User] = relationship(back_populates="tasks")

    def __repr__(self) -> str:
        return f"Task(id={self.id}, title={self.title!r}, owner_id={self.owner_id})"
