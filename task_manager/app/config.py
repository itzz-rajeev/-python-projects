"""Application settings, read from environment variables and .env.

Project 2 read ONE variable by hand with os.environ.get(). Here
pydantic-settings does it for every setting at once, and also:
  - converts types ("30" -> 30, '["http://x"]' -> list[str])
  - validates them (a too-short JWT secret stops the app at startup)
  - reads .env automatically (no load_dotenv() call needed)

Priority: real environment variable  >  .env file  >  default below.
Variable names are case-insensitive: DATABASE_URL fills `database_url`.

Java comparison: Spring Boot's @ConfigurationProperties + application.properties.
"""

from functools import lru_cache

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",  # relative to the folder you run uvicorn/pytest from
        env_file_encoding="utf-8",
        extra="ignore",  # unknown variables in .env are not an error
    )

    app_name: str = "Task Manager API"

    # SQLite: a single file, no server needed. For PostgreSQL see LEARNING_GUIDE.md.
    database_url: str = "sqlite:///./tasks.db"
    sql_echo: bool = False  # True prints every SQL statement: great for learning

    # No default on purpose: the app refuses to start without a real secret.
    jwt_secret_key: str = Field(min_length=32)
    jwt_algorithm: str = "HS256"
    access_token_expire_minutes: int = Field(default=30, gt=0)

    # Browser origins allowed to call the API (CORS), e.g. ["http://localhost:3000"]
    cors_origins: list[str] = []


# lru_cache makes this a singleton: Settings() is built once, then reused.
# It is also used as a FastAPI dependency, so tests can override it.
@lru_cache
def get_settings() -> Settings:
    return Settings()  # type: ignore[call-arg]  # values come from the environment
