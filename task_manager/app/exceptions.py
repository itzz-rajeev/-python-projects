"""Application errors and how they become HTTP responses.

Same pattern as Projects 1 and 2: one base class, a few subclasses.
New here: each class carries its HTTP status code, and ONE handler
(registered in main.py) turns any AppError into a JSON response:

    raise NotFoundError("Task 7 not found.")
        ->  HTTP 404   {"detail": "Task 7 not found."}

So the CRUD layer never imports FastAPI and never builds responses.

Java comparison: custom exceptions + a Spring @ControllerAdvice with
@ExceptionHandler methods.
"""

import logging

from fastapi import FastAPI, Request, status
from fastapi.responses import JSONResponse

logger = logging.getLogger("app")


class AppError(Exception):
    status_code: int = status.HTTP_500_INTERNAL_SERVER_ERROR

    def __init__(self, detail: str) -> None:
        super().__init__(detail)
        self.detail = detail


class NotFoundError(AppError):
    status_code = status.HTTP_404_NOT_FOUND


class ConflictError(AppError):
    """The request clashes with existing data, e.g. email already registered."""

    status_code = status.HTTP_409_CONFLICT


class AuthenticationError(AppError):
    """Who are you? Missing, wrong or expired credentials."""

    status_code = status.HTTP_401_UNAUTHORIZED


class PermissionDeniedError(AppError):
    """We know who you are, but you may not do this."""

    status_code = status.HTTP_403_FORBIDDEN


async def app_error_handler(_request: Request, exc: Exception) -> JSONResponse:
    assert isinstance(exc, AppError)
    headers = None
    if isinstance(exc, AuthenticationError):
        # Required by the HTTP spec for 401: tells the client how to authenticate.
        headers = {"WWW-Authenticate": "Bearer"}
    return JSONResponse(
        status_code=exc.status_code, content={"detail": exc.detail}, headers=headers
    )


async def unhandled_error_handler(request: Request, exc: Exception) -> JSONResponse:
    """Last line of defence: a bug became an exception nobody caught.

    Log the full traceback for us, but send the client a generic message:
    stack traces can reveal file paths, SQL and data.
    """
    logger.exception("Unhandled error on %s %s", request.method, request.url.path)
    return JSONResponse(
        status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
        content={"detail": "Internal server error."},
    )


def register_exception_handlers(app: FastAPI) -> None:
    # A handler for a base class also catches all its subclasses.
    app.add_exception_handler(AppError, app_error_handler)
    app.add_exception_handler(Exception, unhandled_error_handler)
