"""Data classes that hold weather data in a clean, typed shape.

The API returns nested JSON (dicts inside dicts inside lists). The rest of
the app should not care about that layout, so we convert it ONCE, here,
into a ``WeatherReport`` object. If the API ever changes its format, this
is the only file to fix.

Java comparison: WeatherReport is like a Java ``record`` plus a static
factory method ``WeatherReport.fromJson(...)``.
"""

from dataclasses import dataclass
from enum import StrEnum
from typing import Any

from weather.exceptions import WeatherServiceError


class Units(StrEnum):
    """Unit system sent to the API as the `units` query parameter.

    StrEnum members ARE strings: Units.METRIC == "metric" is True,
    so they can go straight into the request parameters.
    """

    METRIC = "metric"
    IMPERIAL = "imperial"

    @property
    def temperature_symbol(self) -> str:
        return "°C" if self is Units.METRIC else "°F"

    @property
    def speed_symbol(self) -> str:
        return "m/s" if self is Units.METRIC else "mph"


# @dataclass writes __init__, __repr__ and __eq__ for us (like Lombok @Value).
# frozen=True makes instances immutable: assigning a field raises an error.
@dataclass(frozen=True)
class WeatherReport:
    city: str
    country: str
    description: str
    temperature: float
    feels_like: float
    humidity: int  # percent
    pressure: int  # hPa
    wind_speed: float
    units: Units

    # @classmethod: called on the class, not an instance; `cls` is the class.
    # Java equivalent: public static WeatherReport fromApi(Map json, Units u)
    @classmethod
    def from_api(cls, data: dict[str, Any], units: Units) -> "WeatherReport":
        """Build a report from the JSON dict returned by OpenWeatherMap.

        Example of the part of the JSON we use:
            {
              "name": "London",
              "sys": {"country": "GB"},
              "weather": [{"description": "light rain"}],
              "main": {"temp": 12.3, "feels_like": 11.1,
                       "humidity": 81, "pressure": 1012},
              "wind": {"speed": 4.6}
            }
        """
        try:
            return cls(
                city=data["name"],
                country=data["sys"]["country"],
                # "weather" is a LIST of conditions; the first is the main one.
                description=data["weather"][0]["description"],
                temperature=float(data["main"]["temp"]),
                feels_like=float(data["main"]["feels_like"]),
                humidity=int(data["main"]["humidity"]),
                pressure=int(data["main"]["pressure"]),
                wind_speed=float(data["wind"]["speed"]),
                units=units,
            )
        # KeyError: missing dict key. IndexError: empty list.
        # TypeError/ValueError: wrong type, e.g. None or "abc" where a number belongs.
        except (KeyError, IndexError, TypeError, ValueError) as error:
            raise WeatherServiceError(
                f"Unexpected response from the weather service ({error!r})."
            ) from error

    def summary(self) -> str:
        """Return a multi-line, human-readable description."""
        temp = self.units.temperature_symbol
        return "\n".join(
            [
                f"  {self.city}, {self.country}",
                f"  {self.description.capitalize()}",
                f"  Temperature: {self.temperature:.1f}{temp} "
                f"(feels like {self.feels_like:.1f}{temp})",
                f"  Humidity:    {self.humidity}%",
                f"  Pressure:    {self.pressure} hPa",
                f"  Wind:        {self.wind_speed:.1f} {self.units.speed_symbol}",
            ]
        )
