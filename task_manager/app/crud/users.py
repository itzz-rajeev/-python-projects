"""Database operations for users."""

from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.exceptions import AuthenticationError, ConflictError
from app.models import User
from app.schemas import UserCreate
from app.security import burn_password_check_time, hash_password, verify_password

INVALID_LOGIN = "Incorrect email or password."


def _normalize_email(email: str) -> str:
    # "Raju@Example.com" and "raju@example.com" must be the same account.
    return email.strip().lower()


def get_user(db: Session, user_id: int) -> User | None:
    # db.get() looks up by primary key (and may reuse an already-loaded object).
    return db.get(User, user_id)


def get_user_by_email(db: Session, email: str) -> User | None:
    # select(...).where(...) builds:  SELECT ... FROM users WHERE email = ?
    # The value is sent as a bound PARAMETER, never pasted into the SQL text,
    # which is what makes SQL injection impossible here.
    statement = select(User).where(User.email == _normalize_email(email))
    return db.scalar(statement)  # first result or None


def create_user(db: Session, data: UserCreate) -> User:
    email = _normalize_email(data.email)
    if get_user_by_email(db, email) is not None:
        raise ConflictError("Email is already registered.")

    user = User(
        email=email,
        full_name=data.full_name,
        hashed_password=hash_password(data.password),
    )
    db.add(user)  # INSERT is queued...
    try:
        db.commit()  # ...and sent here, inside a transaction
    except IntegrityError:
        # Two requests registered the same email at the same moment: the
        # UNIQUE constraint in the database is the final safety net.
        db.rollback()
        raise ConflictError("Email is already registered.") from None
    db.refresh(user)  # reload generated values like `id`
    return user


def authenticate_user(db: Session, email: str, password: str) -> User:
    user = get_user_by_email(db, email)
    if user is None:
        burn_password_check_time(password)
        raise AuthenticationError(INVALID_LOGIN)
    if not verify_password(password, user.hashed_password):
        # Same message as above: don't reveal WHICH part was wrong.
        raise AuthenticationError(INVALID_LOGIN)
    return user
