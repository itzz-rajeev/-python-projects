"""Tests for WeatherClient, with NO real network calls.

The client accepts a `session` in its constructor, so we hand it a fake
one. This is dependency injection: in Java you'd pass a Mockito mock.
Tests stay fast, work offline, and never spend API quota.
"""

from typing import Any

import pytest
import requests

from weather import (
    CityNotFoundError,
    InvalidApiKeyError,
    InvalidInputError,
    NetworkError,
    RateLimitError,
    Units,
    WeatherClient,
    WeatherServiceError,
)
from weather.client import BASE_URL


class FakeResponse:
    """Pretends to be requests.Response: only what the client uses."""

    def __init__(self, status_code: int, body: Any = None) -> None:
        self.status_code = status_code
        self._body = body

    def json(self) -> Any:
        if isinstance(self._body, Exception):
            raise self._body
        return self._body


class FakeSession:
    """Pretends to be requests.Session and records every call it receives."""

    def __init__(
        self, response: FakeResponse | None = None, error: Exception | None = None
    ) -> None:
        self.response = response
        self.error = error
        self.calls: list[dict[str, Any]] = []
        self.closed = False

    def get(self, url: str, params: dict[str, str], timeout: float) -> FakeResponse:
        self.calls.append({"url": url, "params": params, "timeout": timeout})
        if self.error is not None:
            raise self.error
        assert self.response is not None
        return self.response

    def close(self) -> None:
        self.closed = True


def make_client(session: FakeSession) -> WeatherClient:
    return WeatherClient("test-key", session=session, timeout=5)  # type: ignore[arg-type]


def test_success_returns_report(sample_api_response: dict[str, Any]) -> None:
    session = FakeSession(FakeResponse(200, sample_api_response))
    report = make_client(session).get_current_weather("London")
    assert report.city == "London"
    assert report.temperature == 12.34


def test_sends_correct_request(sample_api_response: dict[str, Any]) -> None:
    session = FakeSession(FakeResponse(200, sample_api_response))
    make_client(session).get_current_weather("  London  ", Units.IMPERIAL)
    assert session.calls == [
        {
            "url": BASE_URL,
            "params": {"q": "London", "appid": "test-key", "units": "imperial"},
            "timeout": 5,
        }
    ]


@pytest.mark.parametrize("city", ["", "   "])
def test_empty_city_raises_without_request(city: str) -> None:
    session = FakeSession()
    with pytest.raises(InvalidInputError):
        make_client(session).get_current_weather(city)
    assert session.calls == []  # never hit the network


@pytest.mark.parametrize(
    ("status", "expected_error"),
    [
        (401, InvalidApiKeyError),
        (404, CityNotFoundError),
        (429, RateLimitError),
        (500, WeatherServiceError),
        (503, WeatherServiceError),
    ],
)
def test_http_errors_are_translated(status: int, expected_error: type) -> None:
    session = FakeSession(FakeResponse(status, {"message": "whatever"}))
    with pytest.raises(expected_error):
        make_client(session).get_current_weather("London")


@pytest.mark.parametrize(
    "network_error",
    [
        requests.Timeout(),
        requests.ConnectionError(),
        requests.RequestException(),
    ],
)
def test_network_errors_become_network_error(network_error: Exception) -> None:
    session = FakeSession(error=network_error)
    with pytest.raises(NetworkError):
        make_client(session).get_current_weather("London")


def test_network_error_does_not_leak_api_key() -> None:
    leaky = requests.ConnectionError(f"failed: {BASE_URL}?q=London&appid=test-key")
    session = FakeSession(error=leaky)
    with pytest.raises(NetworkError) as caught:
        make_client(session).get_current_weather("London")
    assert "test-key" not in str(caught.value)
    assert caught.value.__cause__ is None  # `from None` dropped the original


def test_invalid_json_raises() -> None:
    session = FakeSession(FakeResponse(200, ValueError("not json")))
    with pytest.raises(WeatherServiceError):
        make_client(session).get_current_weather("London")


def test_non_object_json_raises() -> None:
    session = FakeSession(FakeResponse(200, ["a", "list"]))
    with pytest.raises(WeatherServiceError):
        make_client(session).get_current_weather("London")


def test_with_block_closes_session() -> None:
    session = FakeSession()
    with make_client(session):
        pass
    assert session.closed
