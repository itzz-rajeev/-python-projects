"""Tests for reading the API key from the environment.

`monkeypatch` is a built-in pytest fixture that changes things (like
environment variables) for one test and restores them afterwards.
"""

import pytest

from weather import API_KEY_ENV_VAR, ConfigurationError, get_api_key


def test_returns_key_when_set(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv(API_KEY_ENV_VAR, "  abc123  ")
    assert get_api_key() == "abc123"  # surrounding spaces are stripped


def test_missing_key_raises(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv(API_KEY_ENV_VAR, raising=False)
    with pytest.raises(ConfigurationError):
        get_api_key()


def test_blank_key_raises(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv(API_KEY_ENV_VAR, "   ")
    with pytest.raises(ConfigurationError):
        get_api_key()
