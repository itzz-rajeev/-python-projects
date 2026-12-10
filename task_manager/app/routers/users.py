"""Endpoints about the logged-in user."""

from fastapi import APIRouter

from app.dependencies import CurrentUser
from app.models import User
from app.schemas import UserRead

router = APIRouter(prefix="/users", tags=["users"])


@router.get("/me", response_model=UserRead, summary="Get the logged-in user")
def read_current_user(user: CurrentUser) -> User:
    # All the auth work happened in the get_current_user dependency.
    return user
