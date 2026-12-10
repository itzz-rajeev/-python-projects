"""Creates and configures the FastAPI application.

Run with:   uvicorn app.main:app --reload
            (module app/main.py, variable `app`; --reload restarts on code changes)
Docs:       http://127.0.0.1:8000/docs   (Swagger UI, generated automatically)
            http://127.0.0.1:8000/redoc  (alternative docs view)

Java comparison: the @SpringBootApplication class + its configuration.
"""

import logging
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import RedirectResponse

from app import models  # noqa: F401  (importing registers the tables on Base)
from app.config import get_settings
from app.database import Base, engine
from app.exceptions import register_exception_handlers
from app.middleware import request_context_middleware
from app.routers import auth, tasks, users

logging.basicConfig(
    level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s"
)


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    """Code before `yield` runs at startup, code after it at shutdown."""
    # CREATE TABLE for every model that doesn't have a table yet.
    # Fine for learning; real projects use migrations (Alembic) instead,
    # because create_all never ALTERs an existing table.
    Base.metadata.create_all(bind=engine)
    yield
    engine.dispose()  # close pooled connections


def create_app() -> FastAPI:
    """Application factory: tests can build a fresh app the same way."""
    settings = get_settings()
    app = FastAPI(
        title=settings.app_name,
        version="1.0.0",
        description=(
            "Task management API with user registration, JWT authentication "
            "and per-user task CRUD.\n\n"
            "**How to try it:** `POST /auth/register`, then click **Authorize** "
            "and log in with your email as the username."
        ),
        lifespan=lifespan,
    )

    # Middleware added LAST runs FIRST (it is the outermost layer).
    app.middleware("http")(request_context_middleware)
    if settings.cors_origins:
        # Lets JavaScript on these origins (e.g. a React app) call this API.
        app.add_middleware(
            CORSMiddleware,
            allow_origins=settings.cors_origins,
            allow_methods=["*"],
            allow_headers=["*"],
        )

    register_exception_handlers(app)

    app.include_router(auth.router)
    app.include_router(users.router)
    app.include_router(tasks.router)

    # include_in_schema=False: a convenience route, not part of the documented API.
    @app.get("/", include_in_schema=False)
    def root() -> RedirectResponse:
        # 307 redirect: the browser goes to /docs automatically.
        return RedirectResponse(url="/docs")

    @app.get("/health", tags=["health"], summary="Is the API up?")
    def health() -> dict[str, str]:
        return {"status": "ok"}

    return app


app = create_app()
