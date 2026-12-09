"""Custom exceptions for the weather app.

Same idea as Project 1: one base class, ``WeatherError``, so main.py can
catch every weather problem with a single ``except WeatherError``.

Each subclass maps to one thing that can go wrong when talking to a
remote API. Notice that none of them mention ``requests``: the rest of the
app never needs to know which HTTP library we use.
"""


class WeatherError(Exception):
    """Base class for every error raised by the weather package."""


class ConfigurationError(WeatherError):
    """Raised when a required setting (like the API key) is missing."""


class InvalidInputError(WeatherError):
    """Raised when the user's input can't be sent to the API (e.g. empty city)."""


class NetworkError(WeatherError):
    """Raised when the API can't be reached: no internet, DNS failure, timeout."""


class InvalidApiKeyError(WeatherError):
    """Raised when the API answers 401 Unauthorized."""


class CityNotFoundError(WeatherError):
    """Raised when the API answers 404 Not Found."""


class RateLimitError(WeatherError):
    """Raised when the API answers 429 Too Many Requests."""


class WeatherServiceError(WeatherError):
    """Raised for any other bad answer: 5xx errors, invalid JSON, missing fields."""
