"""Tests for JSON -> WeatherReport conversion and formatting."""

from typing import Any

import pytest

from weather import Units, WeatherReport, WeatherServiceError


def test_from_api_parses_all_fields(sample_api_response: dict[str, Any]) -> None:
    report = WeatherReport.from_api(sample_api_response, Units.METRIC)
    assert report == WeatherReport(
        city="London",
        country="GB",
        description="light rain",
        temperature=12.34,
        feels_like=11.1,
        humidity=81,
        pressure=1012,
        wind_speed=4.6,
        units=Units.METRIC,
    )


def test_report_is_immutable(sample_api_response: dict[str, Any]) -> None:
    report = WeatherReport.from_api(sample_api_response, Units.METRIC)
    with pytest.raises(AttributeError):  # FrozenInstanceError is a subclass
        report.city = "Paris"  # type: ignore[misc]


@pytest.mark.parametrize("missing_key", ["name", "main", "weather", "wind", "sys"])
def test_missing_field_raises(
    sample_api_response: dict[str, Any], missing_key: str
) -> None:
    del sample_api_response[missing_key]
    with pytest.raises(WeatherServiceError):
        WeatherReport.from_api(sample_api_response, Units.METRIC)


def test_empty_weather_list_raises(sample_api_response: dict[str, Any]) -> None:
    sample_api_response["weather"] = []
    with pytest.raises(WeatherServiceError):
        WeatherReport.from_api(sample_api_response, Units.METRIC)


def test_wrong_type_raises(sample_api_response: dict[str, Any]) -> None:
    sample_api_response["main"]["temp"] = None
    with pytest.raises(WeatherServiceError):
        WeatherReport.from_api(sample_api_response, Units.METRIC)


def test_summary_metric(sample_api_response: dict[str, Any]) -> None:
    summary = WeatherReport.from_api(sample_api_response, Units.METRIC).summary()
    assert "London, GB" in summary
    assert "Light rain" in summary
    assert "12.3°C" in summary
    assert "4.6 m/s" in summary


def test_summary_imperial(sample_api_response: dict[str, Any]) -> None:
    summary = WeatherReport.from_api(sample_api_response, Units.IMPERIAL).summary()
    assert "°F" in summary
    assert "mph" in summary


def test_units_are_strings() -> None:
    assert Units.METRIC == "metric"
    assert Units("imperial") is Units.IMPERIAL
