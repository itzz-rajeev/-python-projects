# Project 3: Task Manager API (FastAPI + SQL) - Learning Guide

The most important project of the series: a real backend with a database,
user accounts, login and per-user data. Read the sections in order. For each
one, read the guide, then the code, then do the exercise.

## Setup and run

```powershell
cd $HOME\python-projects\task_manager
python -m venv venv                    # skip if venv/ exists
.\venv\Scripts\Activate.ps1            # or use .\venv\Scripts\python.exe directly
pip install -r requirements.txt

Copy-Item .env.example .env            # skip if .env exists
python -c "import secrets; print(secrets.token_urlsafe(48))"
notepad .env                           # paste that value into JWT_SECRET_KEY

uvicorn app.main:app --reload          # start the server
pytest -v                              # 65 tests, in-memory DB, no server needed
```

Open **http://127.0.0.1:8000/docs**: the Swagger UI.
1. `POST /auth/register` → **Try it out** → send an email and password.
2. Click **Authorize** (top right) → type the email as *username*, then the password.
3. Every 🔒 endpoint now sends your token automatically. Create and list tasks.

The SQLite database is the file `tasks.db`. Delete it to start fresh.

## Architecture

```
task_manager/
├── app/
│   ├── main.py          <- builds the app: middleware, error handlers, routers
│   ├── config.py        <- Settings from env / .env            (@ConfigurationProperties)
│   ├── database.py      <- engine, Session, get_db             (DataSource, EntityManager)
│   ├── models.py        <- SQL tables: User 1──* Task          (@Entity)
│   ├── schemas.py       <- JSON in/out shapes + validation     (DTOs + Bean Validation)
│   ├── security.py      <- Argon2 hashing, JWT create/verify
│   ├── exceptions.py    <- AppError -> HTTP status             (@ControllerAdvice)
│   ├── dependencies.py  <- DI: db, current user, owned task    (@Autowired, per request)
│   ├── middleware.py    <- request ID + timing                 (Servlet Filter)
│   ├── crud/            <- database operations                 (Repository/Service)
│   └── routers/         <- endpoints: auth, users, tasks       (@RestController)
├── tests/               <- pytest + TestClient + in-memory SQLite
├── .env.example         <- settings template (committed)
├── .env                 <- your settings + JWT secret (NOT committed)
├── docker-compose.yml   <- local PostgreSQL
└── requirements*.txt
```

**Layers (each only calls the one below):**
```
routers   HTTP in/out. Thin.            knows FastAPI
   │
crud      business + database logic     knows SQLAlchemy, raises AppError
   │
models    tables                        knows SQLAlchemy
```

### Flow of one request: `PATCH /tasks/7` with `{"status": "done"}`

```
1. uvicorn receives the HTTP request, hands it to FastAPI
2. middleware.py      assigns request ID, starts timer
3. routing            matches PATCH /tasks/{task_id} -> routers/tasks.py:update_task
4. dependencies       FastAPI builds the parameters of update_task:
     get_owned_task(task_id=7)
       ├─ Path(gt=0)          "7" -> 7, else 422
       ├─ get_current_user
       │    ├─ oauth2_scheme  reads "Authorization: Bearer <jwt>", else 401
       │    ├─ decode_access_token  signature + expiry check, else 401
       │    └─ db.get(User, id)     user exists & active, else 401/403
       └─ crud.get_task(owner_id=user.id, task_id=7)   else 404
     body -> TaskUpdate  (Pydantic validates; "done" must be a TaskStatus, else 422)
5. update_task        crud.update_task: model_dump(exclude_unset=True) -> {"status": "done"}
                      setattr(...) ; db.commit()  -> UPDATE tasks SET status=?, updated_at=? WHERE id=?
6. response_model     TaskRead filters/serializes the Task object -> JSON
7. get_db finally     session closed
8. middleware.py      adds X-Request-ID, X-Process-Time-Ms, logs one line
```

Any `AppError` raised in steps 4–5 jumps to the handler in `exceptions.py`,
which returns `{"detail": "..."}` with the right status code.

---

## 1. HTTP methods and status codes

| Method | Meaning | Idempotent? | Our endpoint | Success |
|---|---|---|---|---|
| GET | read | yes | `GET /tasks`, `GET /tasks/{id}` | 200 |
| POST | create | **no** (2 calls = 2 tasks) | `POST /tasks`, `/auth/register` | 201 |
| PUT | replace whole resource | yes | `PUT /tasks/{id}` | 200 |
| PATCH | change some fields | usually | `PATCH /tasks/{id}` | 200 |
| DELETE | delete | yes | `DELETE /tasks/{id}` | 204 (no body) |

*Idempotent* = doing it twice has the same effect as once.

Errors used by this API: **401** not logged in / bad token, **403** logged in
but not allowed (disabled account), **404** not found (or not yours),
**409** conflict (email taken), **422** validation failed, **500** our bug.

**PUT vs PATCH** (see `test_put_replaces_every_field` vs
`test_patch_changes_only_sent_fields`): PUT `{"title": "New"}` resets
description and priority to defaults; PATCH changes only the title.

## 2. config.py: settings

`Settings(BaseSettings)` reads every field from environment variables or
`.env`, converts types and validates. `jwt_secret_key` has **no default** and
`min_length=32`, so the app refuses to start with a missing or weak secret
(fail fast, like Project 2's missing API key).

`@lru_cache` on `get_settings()` = build once, reuse (a singleton).

**Exercise:** Set `SQL_ECHO=true` in `.env`, restart, and create a task in
Swagger. Read the SQL that SQLAlchemy prints.

## 3. SQL fundamentals + database.py + models.py

The ORM writes SQL for you, but you must understand the SQL it writes:

| SQL | ORM code (crud/) |
|---|---|
| `CREATE TABLE tasks (...)` | `Base.metadata.create_all()` (main.py lifespan) |
| `INSERT INTO tasks (title, ...) VALUES (?, ...)` | `db.add(task); db.commit()` |
| `SELECT * FROM tasks WHERE id = ? AND owner_id = ?` | `select(Task).where(Task.id == ..., Task.owner_id == ...)` |
| `UPDATE tasks SET status = ? WHERE id = ?` | `task.status = ...; db.commit()` |
| `DELETE FROM tasks WHERE id = ?` | `db.delete(task); db.commit()` |
| `SELECT count(*) FROM (...)` | `select(func.count()).select_from(query.subquery())` |
| `ORDER BY ... LIMIT 20 OFFSET 40` | `.order_by(...).limit(20).offset(40)` |
| `WHERE title ILIKE '%milk%'` | `Task.title.ilike("%milk%")` |

**Key concepts**
- **Primary key** `id`: unique row identifier, auto-numbered.
- **Foreign key** `tasks.owner_id → users.id`: the database refuses a task
  whose owner doesn't exist. `ON DELETE CASCADE` deletes tasks with their user.
- **Relationship** (`relationship(back_populates=...)`): Python-side link, so
  `user.tasks` is a list and `task.owner` is a `User`. One-to-many.
- **UNIQUE** on `users.email`: the database is the final guard against duplicates.
- **Index** on `email`, `owner_id`, `status`: fast lookups (like a book index).
- **Transaction**: `commit()` saves all pending changes together, `rollback()`
  undoes them (see `create_user`).
- **SQL injection**: never build SQL with f-strings. SQLAlchemy sends values
  as *parameters* (`?`), so `' OR 1=1 --` is just text.

**Session per request**: `get_db` opens a session, FastAPI injects it, and the
`finally` closes it, even after errors.

**Exercise:** Open the database with Python and run SQL yourself:
```powershell
python -c "import sqlite3; c=sqlite3.connect('tasks.db'); print(c.execute('SELECT id,title,status,owner_id FROM tasks').fetchall())"
```
Then write a SQL query that counts tasks per status (`GROUP BY`).

## 4. schemas.py: Pydantic

| Pydantic | Java |
|---|---|
| `class TaskCreate(BaseModel)` | DTO class |
| `Field(min_length=1, max_length=200)` | `@NotBlank @Size(max=200)` |
| `EmailStr` | `@Email` |
| `TaskStatus` enum field | enum field; any other string → 422 |
| `ConfigDict(from_attributes=True)` | map an entity to a DTO |
| `model_dump(exclude_unset=True)` | only fields the client actually sent |
| `@field_validator` | custom `ConstraintValidator` |
| `Annotated[datetime, AfterValidator(...)]` | a reusable validated type |

**Why separate models and schemas?** `User` (model) has `hashed_password`;
`UserRead` (schema) doesn't, so it can never leak in a response.
`UserCreate` has `password`; the model never stores it.

**Exercise:** Add a rule that `due_date` cannot be in the past on create
(use `@field_validator("due_date")` and `date.today()`). Write the test first.

## 5. FastAPI parameters (routers/tasks.py)

| Declared as | Comes from | Example |
|---|---|---|
| name in the path `"{task_id}"` | **path** | `/tasks/7` |
| plain type not in path | **query string** | `?status=done&limit=10` |
| Pydantic model | **JSON body** | `{"title": "..."}` |
| `Depends(...)` | **dependency injection** | db, current user |
| `OAuth2PasswordRequestForm` | **form fields** | login |

`Query(ge=1, le=100)` and `Path(gt=0)` validate and document. Wrong types or
values become 422 automatically. `response_model=` filters the output.
`status_code=201` sets the success code.

**Exercise:** Add query parameters `due_before` and `due_after` (dates) to
`GET /tasks`. Touch the router and `crud.list_tasks`, and add tests.

## 6. Dependency injection (dependencies.py)

An endpoint lists what it needs; FastAPI builds it, per request:
```python
def update_task(task: OwnedTask, data: TaskUpdate, db: DbSession) -> Task:
```
`OwnedTask` itself depends on `CurrentUser` and `DbSession`. Within one
request, each dependency runs **once** (the same session is shared).

Why it matters:
- No repeated auth/404 code in every endpoint.
- **Testing**: `app.dependency_overrides[get_db] = override_get_db` in
  `tests/conftest.py` swaps the real database for an in-memory one without
  changing any app code.

**Exercise:** Write a dependency `pagination(limit, offset)` that returns a
small dataclass, and use it in `list_tasks` instead of two parameters.

## 7. Authentication: hashing + JWT (security.py, routers/auth.py)

**Registration**
```
password ──Argon2(random salt)──► "$argon2id$v=19$m=65536,t=3,p=4$...."  -> stored
```
**Login** (`POST /auth/token`, form fields `username` + `password`)
```
find user by email ─► verify(password, stored hash) ─► create JWT {sub: "1", exp: now+30min}
                                                        signed with JWT_SECRET_KEY (HS256)
```
**Every protected request**
```
Authorization: Bearer eyJhbGciOi...  ─► check signature + expiry ─► load user ─► endpoint
```

Security details worth noticing:
- Wrong password and unknown email give the **same message**, and the
  unknown-email path still spends time hashing (`burn_password_check_time`),
  so attackers can't discover which emails are registered.
- `algorithms=[...]` is fixed by the server, so a token saying `"alg": "none"`
  is rejected (`test_alg_none_token_is_rejected`).
- A JWT is **signed, not encrypted**. Paste one into https://jwt.io: you'll
  see the user ID and expiry. Never put secrets in it.
- JWTs can't be "logged out" before `exp`. That's why they're short-lived.
  (Real systems add refresh tokens, or a deny-list.)
- Changing `JWT_SECRET_KEY` instantly invalidates every token.
- Users only see their own tasks: every query filters by `owner_id`, and
  someone else's task returns **404, not 403**, so its existence isn't revealed.

**Exercise:** Add `POST /users/me/password` (body: `current_password`,
`new_password`). Verify the current one, hash and save the new one.

## 8. Exception handling (exceptions.py)

```
crud raises NotFoundError("Task 7 not found.")
  -> app_error_handler -> 404 {"detail": "Task 7 not found."}
```
- CRUD code never imports FastAPI or builds responses.
- 401 responses include `WWW-Authenticate: Bearer` (HTTP spec).
- Unexpected exceptions → `unhandled_error_handler`: full traceback in the
  **log**, generic `"Internal server error."` to the **client**.
- Validation errors (422) are produced by FastAPI itself, with details of
  which field failed and why.

## 9. Middleware (middleware.py, main.py)

Runs around **every** request. Ours adds `X-Request-ID` and
`X-Process-Time-Ms` headers and logs `POST /tasks -> 201 (3.1 ms) [id]`.
`CORSMiddleware` (enabled when `CORS_ORIGINS` is set) lets a browser app on
another origin call the API (needed for a React front end later).

**Exercise:** Add a middleware that rejects requests with a body larger than
1 MB (check the `Content-Length` header) with status 413.

## 10. Swagger / OpenAPI

FastAPI generates an **OpenAPI** description (`/openapi.json`) from your
type hints, schemas, `summary=` and `description=`. Swagger UI (`/docs`) and
ReDoc (`/redoc`) render it. Front-end developers and tools (Postman, code
generators) read the same file. Better types = better docs, for free.

## 11. Switching to PostgreSQL

The code is database-agnostic. Only the URL and driver change.
1. Install Docker Desktop, then: `docker compose up -d` (starts Postgres 17).
2. `pip install -r requirements-postgres.txt` (adds the `psycopg` driver).
3. In `.env`: `DATABASE_URL=postgresql+psycopg://tasks:tasks@localhost:5432/tasks`
4. `uvicorn app.main:app --reload`. Tables are created on startup.

Differences you may notice: Postgres stores timezones (SQLite doesn't; that's
why `UtcDatetime` exists in schemas.py), enforces types and lengths strictly,
and handles many simultaneous users.

**Next step in real projects: Alembic migrations.** `create_all` only creates
missing tables; it never adds a column to an existing one. Alembic generates
versioned `ALTER TABLE` scripts, like Flyway/Liquibase in Java.

## 12. Tests

| File | Covers |
|---|---|
| `conftest.py` | in-memory DB (`StaticPool`), `dependency_overrides`, helper fixtures |
| `test_security.py` | hashing, salts, JWT round-trip, expired/forged/tampered/`alg:none` tokens |
| `test_auth.py` | register, duplicate (409), validation (422), login, `/users/me`, expired token, disabled user |
| `test_tasks.py` | CRUD, PUT vs PATCH, null handling, ownership isolation, filters, sort, pagination, cascade |
| `test_app.py` | health, middleware headers, generic 500, OpenAPI schema |

`TestClient` calls the app in-process: no server, no network, fast.

---

## Interview questions

1. Difference between PUT and PATCH? What does "idempotent" mean? Is POST idempotent?
2. 401 vs 403? Why does this API return 404 for another user's task?
3. Path parameter vs query parameter vs request body: when to use each?
4. What is an ORM? Show the SQL behind `select(Task).where(Task.owner_id == 1)`.
5. What is a foreign key? What does `ON DELETE CASCADE` do?
6. What is a transaction? When would you call `rollback()`?
7. How does SQLAlchemy prevent SQL injection?
8. Why have separate Pydantic schemas and SQLAlchemy models?
9. What does `model_dump(exclude_unset=True)` do and why does PATCH need it?
10. Explain dependency injection in FastAPI. How do the tests use it?
11. Why hash passwords? Why Argon2 instead of SHA-256? What is a salt?
12. What's inside a JWT? Is it encrypted? How does the server trust it?
13. How would you "log out" a user with JWTs?
14. What is middleware? Give two uses.
15. Why does `create_all` not replace migrations?
16. Why must the JWT secret not have a default value in code?

## Progress checklist

- [ ] Ran the server, registered, authorized and used every endpoint in /docs
- [ ] Ran `pytest -v`
- [ ] Watched the SQL with `SQL_ECHO=true`
- [ ] Decoded my token on jwt.io
- [ ] Exercise: no past due dates
- [ ] Exercise: `due_before` / `due_after` filters
- [ ] Exercise: change password endpoint
- [ ] Exercise: pagination dependency
- [ ] Exercise: 413 middleware
- [ ] Ran it on PostgreSQL
- [ ] Answered the interview questions out loud
