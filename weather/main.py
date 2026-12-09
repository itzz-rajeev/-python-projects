"""Command-line entry point for the weather app (the "Controller").

Only this file talks to the user. The `weather` package does the HTTP work.

Run with:  python main.py
"""

import sys

from dotenv import load_dotenv

from weather import ConfigurationError, Units, WeatherClient, WeatherError, get_api_key


def show_menu(units: Units) -> None:
    print("\n=== Python Weather ===")
    print("  Type a city name (e.g. Hyderabad or London,GB), or:")
    print("  1. Current weather for a city")
    print(f"  u. Switch units (now: {units.value})")
    print("  q. Quit")


def show_weather(client: WeatherClient, units: Units, city: str = "") -> None:
    # Default parameter value: callers may pass the city or let us ask for it.
    # (Java would need two overloaded methods for this.)
    if not city:
        city = input("  City (e.g. London or London,GB): ").strip()
    if not city:
        print("  Please enter a city name.")
        return
    print(f"  Fetching weather for {city}...")
    try:
        report = client.get_current_weather(city, units)
    except WeatherError as error:
        print(f"  Error: {error}")
        return
    print(report.summary())


def toggle_units(units: Units) -> Units:
    # Conditional expression, Python's version of Java's `cond ? a : b`.
    return Units.IMPERIAL if units is Units.METRIC else Units.METRIC


def main() -> int:
    # Reads the .env file (if there is one) and copies its KEY=value lines
    # into os.environ. Variables already set in the shell win over .env.
    load_dotenv()

    try:
        api_key = get_api_key()
    except ConfigurationError as error:
        print(f"Error: {error}")
        return 1  # non-zero exit code = "something went wrong", like System.exit(1)

    units = Units.METRIC
    # `with` closes the client's HTTP session at the end, even on errors.
    with WeatherClient(api_key) as client:
        while True:
            show_menu(units)
            # Keep the original text for city names; lowercase only for matching.
            raw_choice = input("Choose an option or city: ").strip()
            choice = raw_choice.lower()
            match choice:
                case "1":
                    show_weather(client, units)
                case "u":
                    units = toggle_units(units)
                    print(f"  Units set to {units.value}.")
                case "q":
                    print("Goodbye!")
                    return 0
                case "":
                    print("  Type a city name or choose an option.")
                case _:
                    # Anything that isn't a menu option is treated as a city.
                    show_weather(client, units, raw_choice)


if __name__ == "__main__":
    try:
        sys.exit(main())  # the returned int becomes the process exit code
    except (KeyboardInterrupt, EOFError):
        print("\nGoodbye!")
