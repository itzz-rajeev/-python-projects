"""Weather package: public API re-exported for `from weather import ...`."""

from weather.client import WeatherClient
from weather.config import API_KEY_ENV_VAR, get_api_key
from weather.exceptions import (
    CityNotFoundError,
    ConfigurationError,
    InvalidApiKeyError,
    InvalidInputError,
    NetworkError,
    RateLimitError,
    WeatherError,
    WeatherServiceError,
)
from weather.models import Units, WeatherReport

__all__ = [
    "API_KEY_ENV_VAR",
    "CityNotFoundError",
    "ConfigurationError",
    "InvalidApiKeyError",
    "InvalidInputError",
    "NetworkError",
    "RateLimitError",
    "Units",
    "WeatherClient",
    "WeatherError",
    "WeatherReport",
    "WeatherServiceError",
    "get_api_key",
]
