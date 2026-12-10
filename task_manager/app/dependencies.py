"""Reusable dependencies, injected into endpoints with Depends().

Dependency injection in FastAPI: an endpoint declares WHAT it needs as a
parameter; FastAPI figures out HOW to build it, by calling these functions
(which can depend on other dependencies, forming a tree):

    get_owned_task
      ├── get_current_user
      │     ├── oauth2_scheme   (reads the "Authorization: Bearer ..." header)
      │     ├── get_db
      │     └── get_settings
      └── get_db              (same request -> same session, built only once)

Tests swap any of these with app.dependency_overrides[...], e.g. to use a
test database.

Java comparison: Spring's @Autowired / constructor injection, but resolved
per request and declared on the method parameters.
"""

from typing import Annotated

from fastapi import Depends, Path
from fastapi.security import OAuth2PasswordBearer
from sqlalchemy.orm import Session

from app.config import Settings, get_settings
from app.crud import tasks as tasks_crud
from app.crud import users as users_crud
from app.database import get_db
from app.exceptions import AuthenticationError, PermissionDeniedError
from app.models import Task, User
from app.security import decode_access_token

# Extracts the token from the Authorization header, returns 401 if it's missing,
# and adds the "Authorize" button to Swagger UI (which logs in via tokenUrl).
oauth2_scheme = OAuth2PasswordBearer(tokenUrl="/auth/token")

# Annotated[Type, Depends(...)] = "a value of Type, produced by this dependency".
# Naming them once keeps endpoint signatures short.
DbSession = Annotated[Session, Depends(get_db)]
AppSettings = Annotated[Settings, Depends(get_settings)]
Token = Annotated[str, Depends(oauth2_scheme)]


def get_current_user(token: Token, db: DbSession, settings: AppSettings) -> User:
    subject = decode_access_token(token, settings)  # raises 401 if invalid/expired
    try:
        user_id = int(subject)
    except ValueError:
        raise AuthenticationError("Could not validate credentials.") from None

    user = users_crud.get_user(db, user_id)
    if user is None:  # valid token, but the user has since been deleted
        raise AuthenticationError("Could not validate credentials.")
    if not user.is_active:
        raise PermissionDeniedError("This account is disabled.")
    return user


CurrentUser = Annotated[User, Depends(get_current_user)]


def get_owned_task(
    task_id: Annotated[int, Path(gt=0, description="The task's ID.")],
    user: CurrentUser,
    db: DbSession,
) -> Task:
    """Load a task that belongs to the current user, or 404."""
    return tasks_crud.get_task(db, owner_id=user.id, task_id=task_id)


OwnedTask = Annotated[Task, Depends(get_owned_task)]
