"""Tests for the Calculator class and number formatting."""

import pytest

from calculator import (
    Calculator,
    DivisionByZeroError,
    InvalidInputError,
    UnknownOperationError,
    format_number,
)


@pytest.fixture
def calculator() -> Calculator:
    """A fresh Calculator for each test (like JUnit's @BeforeEach)."""
    return Calculator()


def test_calculate_returns_result(calculator: Calculator) -> None:
    assert calculator.calculate("add", [2, 3]) == 5


def test_calculate_records_history(calculator: Calculator) -> None:
    calculator.calculate("add", [2, 3])
    calculator.calculate("square_root", [9])
    assert calculator.history == ["2 + 3 = 5", "√9 = 3"]


def test_failed_calculation_is_not_recorded(calculator: Calculator) -> None:
    with pytest.raises(DivisionByZeroError):
        calculator.calculate("divide", [1, 0])
    assert calculator.history == []


def test_unknown_operation_raises(calculator: Calculator) -> None:
    with pytest.raises(UnknownOperationError):
        calculator.calculate("logarithm", [10])


def test_wrong_operand_count_raises(calculator: Calculator) -> None:
    with pytest.raises(InvalidInputError):
        calculator.calculate("add", [1])


def test_clear_history(calculator: Calculator) -> None:
    calculator.calculate("multiply", [2, 4])
    calculator.clear_history()
    assert calculator.history == []


@pytest.mark.parametrize(
    ("value", "expected"),
    [(5.0, "5"), (2.5, "2.5"), (0.1 + 0.2, "0.3"), (120, "120"), (-3.0, "-3")],
)
def test_format_number(value: float, expected: str) -> None:
    assert format_number(value) == expected
