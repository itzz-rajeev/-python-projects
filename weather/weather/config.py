"""Reads settings from environment variables.

Why environment variables? An API key is a password. If you write it in
the code, it ends up in Git, in screenshots, in chat messages. Instead the
code asks the *environment* for it at runtime.

Java comparison:  System.getenv("OPENWEATHER_API_KEY")
Python:           os.environ.get("OPENWEATHER_API_KEY")

This module only *reads* os.environ. Loading the .env file into os.environ
is main.py's job (see load_dotenv there), so tests can control the
environment without touching any file.
"""

import os

from weather.exceptions import ConfigurationError

API_KEY_ENV_VAR = "OPENWEATHER_API_KEY"


def get_api_key() -> str:
    """Return the API key, or raise ConfigurationError if it isn't set."""
    # .get() returns the default ("") instead of raising KeyError when missing.
    api_key = os.environ.get(API_KEY_ENV_VAR, "").strip()
    if not api_key:  # empty string is "falsy"
        raise ConfigurationError(
            f"{API_KEY_ENV_VAR} is not set. Copy .env.example to .env "
            "and put your OpenWeatherMap key in it."
        )
    return api_key
