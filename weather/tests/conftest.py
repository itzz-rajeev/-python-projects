"""Shared test helpers.

pytest automatically loads conftest.py, and every fixture defined here is
available to all test files without importing it.
"""

from typing import Any

import pytest


@pytest.fixture
def sample_api_response() -> dict[str, Any]:
    """A trimmed copy of a real OpenWeatherMap /weather response."""
    return {
        "coord": {"lon": -0.13, "lat": 51.51},
        "weather": [{"id": 500, "main": "Rain", "description": "light rain"}],
        "main": {"temp": 12.34, "feels_like": 11.1, "humidity": 81, "pressure": 1012},
        "wind": {"speed": 4.6, "deg": 230},
        "sys": {"country": "GB"},
        "name": "London",
        "cod": 200,
    }
