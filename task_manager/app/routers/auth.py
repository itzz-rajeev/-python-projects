"""Registration and login."""

from typing import Annotated

from fastapi import APIRouter, Depends, status
from fastapi.security import OAuth2PasswordRequestForm

from app.crud import users as users_crud
from app.dependencies import AppSettings, DbSession
from app.models import User
from app.schemas import Token, UserCreate, UserRead
from app.security import create_access_token

# prefix: every path below starts with /auth. tags: grouping in Swagger UI.
router = APIRouter(prefix="/auth", tags=["auth"])


@router.post(
    "/register",
    response_model=UserRead,  # filters the output: hashed_password is never sent
    status_code=status.HTTP_201_CREATED,  # 201 = "a new resource was created"
    summary="Create a new account",
)
def register(data: UserCreate, db: DbSession) -> User:
    # `data` is a Pydantic model, so FastAPI reads it from the JSON BODY.
    # Invalid JSON or fields -> FastAPI answers 422 before this line runs.
    return users_crud.create_user(db, data)


@router.post("/token", response_model=Token, summary="Log in and get an access token")
def login(
    # OAuth2 standard: login is sent as FORM fields `username` and `password`
    # (not JSON). We use the email as the username. This is what makes the
    # Swagger "Authorize" button work.
    form: Annotated[OAuth2PasswordRequestForm, Depends()],
    db: DbSession,
    settings: AppSettings,
) -> Token:
    user = users_crud.authenticate_user(db, form.username, form.password)
    access_token = create_access_token(str(user.id), settings)
    return Token(access_token=access_token)
