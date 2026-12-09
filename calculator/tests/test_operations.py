"""Tests for the pure math functions.

pytest finds every function whose name starts with `test_` and runs it.
A plain `assert` is enough; there's no need for JUnit's assertEquals.
"""

import math

import pytest

from calculator import operations
from calculator.exceptions import DivisionByZeroError, InvalidInputError


def test_add() -> None:
    assert operations.add(2, 3) == 5


def test_subtract() -> None:
    assert operations.subtract(2, 5) == -3


def test_multiply() -> None:
    assert operations.multiply(4, 2.5) == 10


def test_divide() -> None:
    assert operations.divide(7, 2) == 3.5


def test_divide_by_zero_raises() -> None:
    # Like JUnit's assertThrows(...)
    with pytest.raises(DivisionByZeroError):
        operations.divide(1, 0)


def test_float_addition_is_approximate() -> None:
    # 0.1 + 0.2 is 0.30000000000000004 in floating point, so compare with isclose.
    assert math.isclose(operations.add(0.1, 0.2), 0.3)


def test_power() -> None:
    assert operations.power(2, 10) == 1024


def test_power_negative_base_fractional_exponent_raises() -> None:
    with pytest.raises(InvalidInputError):
        operations.power(-8, 0.5)


def test_power_zero_to_negative_raises() -> None:
    with pytest.raises(DivisionByZeroError):
        operations.power(0, -1)


def test_power_overflow_raises() -> None:
    with pytest.raises(InvalidInputError):
        operations.power(10.0, 400)


def test_square_root() -> None:
    assert operations.square_root(16) == 4


def test_square_root_negative_raises() -> None:
    with pytest.raises(InvalidInputError):
        operations.square_root(-1)


def test_modulus() -> None:
    assert operations.modulus(10, 3) == 1


def test_modulus_by_zero_raises() -> None:
    with pytest.raises(DivisionByZeroError):
        operations.modulus(10, 0)


def test_percentage() -> None:
    assert operations.percentage(20, 50) == 10


# parametrize runs one test several times with different inputs.
@pytest.mark.parametrize(("value", "expected"), [(0, 1), (1, 1), (5, 120), (5.0, 120)])
def test_factorial(value: float, expected: int) -> None:
    assert operations.factorial(value) == expected


@pytest.mark.parametrize("bad_value", [-1, 2.5, 1001])
def test_factorial_invalid_raises(bad_value: float) -> None:
    with pytest.raises(InvalidInputError):
        operations.factorial(bad_value)
