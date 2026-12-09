# Python Projects

A step-by-step Python learning series. Each folder is a self-contained project
with its own `LEARNING_GUIDE.md`, tests and `requirements.txt`.

| # | Project | Concepts |
|---|---|---|
| 1 | [calculator](calculator/) | functions, classes, exceptions, packages, pytest |
| 2 | [weather](weather/) | HTTP/REST, `requests`, JSON, API keys, environment variables |

## Running a project

```powershell
cd <project-folder>
python -m venv venv
.\venv\Scripts\Activate.ps1
pip install -r requirements.txt
pytest
python main.py
```

The weather project needs an OpenWeatherMap API key: copy `weather/.env.example`
to `weather/.env` and put your key there. `.env` is git-ignored.
