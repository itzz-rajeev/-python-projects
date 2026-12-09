# Project 2: Weather App - Learning Guide

Read the files in this order. For each one, read the guide section first,
then the code, then do the exercise **without looking at the answer code**.

## Setup (once)

1. **Get an API key**: sign up at https://home.openweathermap.org/users/sign_up
   (free plan), then copy your key from https://home.openweathermap.org/api_keys.
   A new key can take **up to 2 hours** to start working. Until then you get
   "The API key was rejected".
2. **Put the key in `.env`**:
   ```powershell
   cd $HOME\python-projects\weather
   Copy-Item .env.example .env
   notepad .env                     # replace your_api_key_here with your key
   ```
3. **Run**:
   ```powershell
   .\venv\Scripts\Activate.ps1
   python main.py                   # the app (needs internet + key)
   pytest -v                        # 31 tests (need NEITHER internet NOR a key)
   ```
   On a fresh machine: `python -m venv venv`, activate it, then
   `pip install -r requirements.txt`.

## Architecture

```
weather/
├── main.py              <- UI: menu, input(), print(), loads .env   (Controller)
├── weather/             <- package
│   ├── __init__.py      <- public API
│   ├── config.py        <- reads the API key from os.environ      (@Value / config)
│   ├── client.py        <- HTTP GET + status codes -> exceptions   (RestTemplate wrapper)
│   ├── models.py        <- JSON dict -> WeatherReport object       (DTO / record)
│   └── exceptions.py    <- WeatherError hierarchy
├── tests/               <- pytest, uses a FAKE session (no network)
├── .env.example         <- template, committed
├── .env                 <- your real key, NOT committed (.gitignore)
└── requirements.txt     <- requests, python-dotenv, pytest
```

**Flow for "weather in London":**
```
main.py
  load_dotenv()            .env file  -> os.environ
  get_api_key()            os.environ -> "abc123"          (or ConfigurationError)
  user types "1", "London"
  client.get_current_weather("London", Units.METRIC)
     │  GET https://api.openweathermap.org/data/2.5/weather?q=London&appid=abc123&units=metric
     ▼
  OpenWeatherMap server  -> 200 OK + JSON text
     │
  _check_status(response)  401/404/429/5xx -> our exceptions
  _parse_json(response)    JSON text -> Python dict
  WeatherReport.from_api   dict -> typed, immutable WeatherReport
     ▼
main.py prints report.summary()
```

Every failure (no internet, bad key, unknown city, broken JSON) turns into a
`WeatherError` subclass, and main.py catches them all in one place.

---

## 0. HTTP and REST in 2 minutes

- **REST API**: a server you talk to with HTTP. Each URL is a *resource*
  (`/data/2.5/weather`) and the HTTP **method** says what to do with it.
- **GET** = "give me data", with no body. Inputs go in the **query string**:
  `?q=London&units=metric`. (POST/PUT/DELETE come in Project 3.)
- The server answers with a **status code** and a **body**:

| Code | Meaning | Our exception |
|---|---|---|
| 200 | OK | none, parse the body |
| 401 | Unauthorized (bad or missing key) | `InvalidApiKeyError` |
| 404 | Not found (unknown city) | `CityNotFoundError` |
| 429 | Too many requests (rate limit) | `RateLimitError` |
| 5xx | Server broke | `WeatherServiceError` |

- **JSON** is text that looks like Python dicts/lists:
  `{"name": "London", "main": {"temp": 12.3}}`.
- **API key**: a password that identifies you to the API, so the provider can
  count your requests. Anyone who has it can use your quota.

**Try it in a browser** (replace YOUR_KEY):
`https://api.openweathermap.org/data/2.5/weather?q=London&units=metric&appid=YOUR_KEY`
That's exactly the request the app sends. Look at the raw JSON.

## 1. exceptions.py: modelling failures

Same pattern as Project 1, with more subclasses, one per failure type.
Notice that **none of them mention `requests`**. If we swapped `requests` for
`httpx` tomorrow, main.py wouldn't change. This is the same reason Spring
wraps SQL errors in `DataAccessException`.

**Exercise:** Which exception would you get if your Wi-Fi is off? If you
typed "Lndon"? Predict, then try both.

## 2. config.py: environment variables

| Python | Java |
|---|---|
| `os.environ` (a dict-like object) | `System.getenv()` |
| `os.environ.get("X", "")` | `Optional.ofNullable(System.getenv("X")).orElse("")` |
| `os.environ["X"]` -> `KeyError` if missing | - |

**Where does `.env` come in?** `.env` is just a text file. `load_dotenv()` in
main.py reads it and copies each `KEY=value` into `os.environ`. config.py
doesn't know or care whether the value came from `.env`, from PowerShell
(`$env:OPENWEATHER_API_KEY = "..."`), or from a server's settings. That is
why production servers can use the same code with real environment variables.

**Rules for secrets:**
- Never put a key in code. Never commit `.env` (it's in `.gitignore`).
- Commit `.env.example` with a placeholder so others know what to set.
- Don't print keys or exceptions that might contain them (see client.py).

**Exercise:** Set the key only in PowerShell, with no `.env`:
`$env:OPENWEATHER_API_KEY = "yourkey"; python main.py`. Then rename `.env`
temporarily and open a new terminal. What happens and why?

## 3. models.py: JSON parsing, dataclasses, enums

**Navigating JSON**: `response.json()` gives plain dicts and lists:
```python
data["main"]["temp"]               # dict inside dict
data["weather"][0]["description"]  # list inside dict: first element
```
Each `[...]` can fail: `KeyError` (missing key), `IndexError` (empty list),
`TypeError` (indexing `None`). `from_api` catches all of them and raises
**one** `WeatherServiceError`, so callers don't need to know the JSON layout.

**`@dataclass(frozen=True)`**: Python writes the constructor, `__repr__`
(the Java `toString`) and `__eq__` (the Java `equals`) from the field list.
`frozen=True` = immutable. Very close to a Java `record`.

**`@classmethod`**: a factory method. `cls` is the class itself, so
`cls(city=..., ...)` calls the constructor. In Java you'd write a
`static WeatherReport fromApi(...)`.

**`StrEnum`**: `Units.METRIC` is a real enum *and* a real string
(`== "metric"`), so it can go straight into the query parameters.

**Format specs**: `f"{12.345:.1f}"` -> `"12.3"` (Java `String.format("%.1f")`).

**Exercise:** Add `sunrise` and `sunset` to `WeatherReport`. They're in
`data["sys"]` as **Unix timestamps** (seconds since 1970). Convert them with
`datetime.fromtimestamp(...)` and show them as `HH:MM` in `summary()`.
Update `conftest.py` and add a test.

## 4. client.py: the requests library

```python
response = session.get(BASE_URL, params={"q": "London", ...}, timeout=10)
response.status_code   # 200
response.json()        # body text -> dict
```

| Concept | Why it matters |
|---|---|
| `params=` dict | requests builds and **URL-encodes** the query string (`São Paulo` is safe) |
| `timeout=10` | without it, a hung server freezes your app **forever** |
| `requests.Session` | reuses the connection; like a pooled `HttpClient` |
| `except requests.Timeout` before `RequestException` | specific first: `except` is checked top to bottom, like Java `catch` |
| `raise ... from None` | the original error contains the URL **with your API key**; we drop it |
| `__enter__` / `__exit__` | makes `with WeatherClient(...) as client:` work (try-with-resources) |
| `@staticmethod` | a method that doesn't use `self` (Java `static`) |
| `200 <= status < 300` | chained comparison, the whole 2xx success range |

**Dependency injection**: the constructor takes an optional `session`. The
real app passes nothing (a real `requests.Session` is created). Tests pass a
`FakeSession`. The client can't tell the difference: this is **duck typing**.
"If it has a `.get()` that returns something with `.status_code` and
`.json()`, it's good enough." Java needs an interface for this; Python doesn't.

**Exercise:** Add `get_weather_by_coordinates(lat, lon, units)` using the
`lat` and `lon` params instead of `q`. Avoid copy-pasting: pull the shared
part into a private `_fetch(params, label)` method.

## 5. main.py: wiring it together

- `load_dotenv()` runs **first**, before anything reads `os.environ`.
- A missing key is caught at startup and the app exits with code `1`
  (`sys.exit(main())`), so it fails fast instead of failing on the first search.
- `with WeatherClient(api_key) as client:` closes the session when the
  loop ends, even on Ctrl+C.
- Only `WeatherError` is caught. A real bug (say, a `NameError`) still
  crashes loudly, which is what you want while developing.

**Exercise:** Add a menu option `r. Recent searches` that lists the last 5
cities looked up successfully, without duplicates.

## 6. tests/: testing code that talks to the network

Real network calls in tests are slow, flaky, need a key, and burn quota.
So the tests use fakes:

| Tool | What it does | Java |
|---|---|---|
| `FakeSession` / `FakeResponse` | hand-written stand-ins with `.get()` / `.json()` | Mockito `mock()` + `when()` |
| `session.calls` list | records what the client sent, so we assert on it | `verify(mock).get(...)` |
| `conftest.py` fixture `sample_api_response` | shared test data, fresh copy per test | `@BeforeEach` in a base class |
| `monkeypatch.setenv` / `delenv` | changes env vars for one test only | system-stubs / Spring `@TestPropertySource` |
| `pytest.raises(E) as caught` | then inspect `caught.value` | `assertThrows` return value |

Notice `test_sends_correct_request`: it checks the **request** (URL,
params, timeout), not only the result.

**Exercise:** Python's standard library has `unittest.mock.Mock`. Rewrite
`test_success_returns_report` using `Mock()` instead of `FakeSession`.
Which version is easier to read?

---

## Interview questions (answer without looking at the code)

1. What is a REST API? What does a GET request do, and where do its inputs go?
2. Name 5 HTTP status codes and what they mean.
3. What does `response.json()` return? What happens if the body isn't JSON?
4. Why must you always pass `timeout=` to `requests.get`?
5. Why store the API key in an environment variable, not in the code?
6. What does `load_dotenv()` do? Why is `.env` in `.gitignore` but `.env.example` isn't?
7. Difference between `os.environ["X"]` and `os.environ.get("X")`?
8. Why does `client.py` convert `requests` exceptions into our own?
9. Why `raise ... from None` in client.py? What could leak otherwise?
10. What does `@dataclass(frozen=True)` generate for you?
11. `@classmethod` vs `@staticmethod` vs a normal method?
12. How do the tests check the client without internet? What is duck typing?
13. Why is the JSON converted into `WeatherReport` instead of passing the dict around?

## Progress checklist

- [ ] Got an API key, created `.env`, ran the app for 3 cities
- [ ] Opened the raw API URL in a browser and read the JSON
- [ ] Ran `pytest -v`
- [ ] Read all files with this guide
- [ ] Exercise: sunrise/sunset
- [ ] Exercise: search by coordinates
- [ ] Exercise: recent searches
- [ ] Exercise: rewrite one test with `unittest.mock.Mock`
- [ ] Answered the interview questions out loud
