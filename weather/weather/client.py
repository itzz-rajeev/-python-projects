"""HTTP client for the OpenWeatherMap "current weather" REST API.

This is the only file that knows about HTTP and the `requests` library.

A GET request is built from:
    URL:     https://api.openweathermap.org/data/2.5/weather
    Params:  ?q=London&appid=<key>&units=metric
and the server answers with:
    Status code: 200 OK / 401 Unauthorized / 404 Not Found / ...
    Body:        JSON text

Java comparison: like a Spring `RestTemplate` / `HttpClient` wrapper,
with the session injected through the constructor (dependency injection)
so tests can pass a fake one and never touch the network.
"""

from typing import Any

import requests

from weather.exceptions import (
    CityNotFoundError,
    InvalidApiKeyError,
    InvalidInputError,
    NetworkError,
    RateLimitError,
    WeatherServiceError,
)
from weather.models import Units, WeatherReport

BASE_URL = "https://api.openweathermap.org/data/2.5/weather"
DEFAULT_TIMEOUT_SECONDS = 10


class WeatherClient:
    def __init__(
        self,
        api_key: str,
        session: requests.Session | None = None,
        timeout: float = DEFAULT_TIMEOUT_SECONDS,
    ) -> None:
        # Leading underscore = "internal, don't use from outside" (no `private` in Python).
        self._api_key = api_key
        # A Session reuses the TCP connection between requests (faster),
        # like a pooled HttpClient in Java. `x or y` returns y if x is None.
        self._session = session or requests.Session()
        self._timeout = timeout

    # __enter__/__exit__ make this usable in a `with` block, which closes the
    # session automatically, like Java's try-with-resources + AutoCloseable.
    def __enter__(self) -> "WeatherClient":
        return self

    def __exit__(self, *exc_info: object) -> None:
        self.close()

    def close(self) -> None:
        self._session.close()

    def get_current_weather(
        self, city: str, units: Units = Units.METRIC
    ) -> WeatherReport:
        """Fetch the current weather for `city`.

        Raises a WeatherError subclass for every kind of failure.
        """
        city = city.strip()
        if not city:
            raise InvalidInputError("Please enter a city name.")

        # requests turns this dict into "?q=...&appid=...&units=..." and
        # URL-encodes it for us ("São Paulo" -> "S%C3%A3o+Paulo").
        params = {"q": city, "appid": self._api_key, "units": units.value}

        try:
            # ALWAYS pass a timeout: without one, requests can wait forever.
            response = self._session.get(BASE_URL, params=params, timeout=self._timeout)
        # Order matters: Timeout and ConnectionError are both subclasses of
        # RequestException, so the specific ones must come first.
        except requests.Timeout:
            raise NetworkError("The weather service took too long to answer.") from None
        except requests.ConnectionError:
            raise NetworkError(
                "Could not connect to the weather service. Check your internet."
            ) from None
        except requests.RequestException:
            # `from None`: the original error text contains the full URL,
            # INCLUDING the API key, so we deliberately don't chain it.
            raise NetworkError("The request to the weather service failed.") from None

        self._check_status(response, city)
        return WeatherReport.from_api(self._parse_json(response), units)

    @staticmethod
    def _check_status(response: requests.Response, city: str) -> None:
        """Turn HTTP error status codes into our own exceptions."""
        status = response.status_code
        if 200 <= status < 300:  # chained comparison: 200 <= status and status < 300
            return
        if status == 401:
            raise InvalidApiKeyError(
                "The API key was rejected. Check OPENWEATHER_API_KEY "
                "(new keys can take up to 2 hours to activate)."
            )
        if status == 404:
            raise CityNotFoundError(f"City '{city}' was not found.")
        if status == 429:
            raise RateLimitError("Too many requests. Wait a minute and try again.")
        raise WeatherServiceError(f"The weather service returned HTTP {status}.")

    @staticmethod
    def _parse_json(response: requests.Response) -> dict[str, Any]:
        """Decode the response body, rejecting anything that isn't a JSON object."""
        try:
            data = response.json()  # JSON text -> Python dict/list (like Jackson)
        except ValueError:  # requests' JSONDecodeError is a ValueError subclass
            raise WeatherServiceError(
                "The weather service sent a response that is not valid JSON."
            ) from None
        if not isinstance(data, dict):
            raise WeatherServiceError("The weather service sent unexpected data.")
        return data
