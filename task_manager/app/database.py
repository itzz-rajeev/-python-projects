"""Database connection setup (SQLAlchemy 2.0).

Three key objects:
  engine        knows HOW to connect (URL, driver, connection pool)
  SessionLocal  a factory that creates Sessions
  Session       one "unit of work": you add/change objects, then commit()

Java comparison: engine ~ DataSource, Session ~ JPA EntityManager,
get_db ~ a request-scoped EntityManager injected by Spring.
"""

import sqlite3
from collections.abc import Iterator

from sqlalchemy import Engine, create_engine, event
from sqlalchemy.orm import DeclarativeBase, Session, sessionmaker

from app.config import get_settings


class Base(DeclarativeBase):
    """Parent class of every table model (models.py)."""


def make_engine(database_url: str, echo: bool = False) -> Engine:
    connect_args = {}
    if database_url.startswith("sqlite"):
        # SQLite connections are single-thread by default; FastAPI may use a
        # different thread per request, and each request gets its own session.
        connect_args["check_same_thread"] = False
    return create_engine(database_url, echo=echo, connect_args=connect_args)


@event.listens_for(Engine, "connect")
def _enable_sqlite_foreign_keys(dbapi_connection: object, _record: object) -> None:
    """SQLite ignores FOREIGN KEY rules unless you switch them on per connection."""
    if isinstance(dbapi_connection, sqlite3.Connection):
        cursor = dbapi_connection.cursor()
        cursor.execute("PRAGMA foreign_keys=ON")
        cursor.close()


_settings = get_settings()
engine = make_engine(_settings.database_url, _settings.sql_echo)

# expire_on_commit=False: objects stay readable after commit() without
# another SELECT, which is what we want when returning them as JSON.
SessionLocal = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


def get_db() -> Iterator[Session]:
    """FastAPI dependency: one Session per request, always closed afterwards.

    A function with `yield` is a generator. FastAPI runs the code before
    `yield`, injects the session into the endpoint, and runs the `finally`
    block after the response is ready, even if the endpoint raised.
    """
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
