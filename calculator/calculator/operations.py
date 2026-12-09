"""Pure math functions.

"Pure" means: same input -> same output, no printing, no input(), no state.
That makes them easy to test and reuse (think of a stateless Spring @Service).

Each function validates its inputs and raises a CalculatorError subclass
instead of letting Python crash with a confusing built-in error.
"""

import math

from calculator.exceptions import DivisionByZeroError, InvalidInputError

MAX_FACTORIAL_INPUT = 1000


def add(a: float, b: float) -> float:
    return a + b


def subtract(a: float, b: float) -> float:
    return a - b


def multiply(a: float, b: float) -> float:
    return a * b


def divide(a: float, b: float) -> float:
    if b == 0:
        raise DivisionByZeroError("Cannot divide by zero.")
    return a / b  # In Python, / always returns a float: 7 / 2 == 3.5


def power(base: float, exponent: float) -> float:
    if base == 0 and exponent < 0:
        raise DivisionByZeroError("Zero cannot be raised to a negative power.")
    if base < 0 and not float(exponent).is_integer():
        # (-8) ** 0.5 would silently return a *complex* number in Python.
        raise InvalidInputError(
            "A negative base needs a whole-number exponent."
        )
    try:
        return base**exponent
    except OverflowError:
        # "from None" hides the original traceback: the user only needs our message.
        raise InvalidInputError("Result is too large to represent.") from None


def square_root(value: float) -> float:
    if value < 0:
        raise InvalidInputError("Cannot take the square root of a negative number.")
    return math.sqrt(value)


def modulus(a: float, b: float) -> float:
    if b == 0:
        raise DivisionByZeroError("Cannot take modulus by zero.")
    return a % b


def percentage(percent: float, value: float) -> float:
    """Return `percent`% of `value`. Example: percentage(20, 50) -> 10.0"""
    return value * percent / 100


def factorial(value: float) -> int:
    if value < 0 or not float(value).is_integer():
        raise InvalidInputError("Factorial needs a non-negative whole number.")
    if value > MAX_FACTORIAL_INPUT:
        raise InvalidInputError(
            f"Factorial input must be at most {MAX_FACTORIAL_INPUT}."
        )
    return math.factorial(int(value))
