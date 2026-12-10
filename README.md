# Python Projects

A step-by-step Python learning series. Each folder is a self-contained project
with its own `LEARNING_GUIDE.md`, tests and `requirements.txt`.

| # | Project | Concepts |
|---|---|---|
| 1 | [calculator](calculator/) | functions, classes, exceptions, packages, pytest |
| 2 | [weather](weather/) | HTTP/REST, `requests`, JSON, API keys, environment variables |
| 3 | [task_manager](task_manager/) | FastAPI, SQL, SQLAlchemy, Pydantic, JWT auth, password hashing, middleware |

## Running a project

```powershell
cd <project-folder>
python -m venv venv
.\venv\Scripts\Activate.ps1
pip install -r requirements.txt
pytest
python main.py
```

Project 3 is a web API: run it with `uvicorn app.main:app --reload` and open
http://127.0.0.1:8000/docs. It needs a `.env` with `JWT_SECRET_KEY` (see
`task_manager/.env.example`).

The weather project needs an OpenWeatherMap API key: copy `weather/.env.example`
to `weather/.env` and put your key there. `.env` is git-ignored.
