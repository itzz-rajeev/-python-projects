"""Custom exceptions for the calculator.

Java comparison:
    class CalculatorException extends RuntimeException { ... }

In Python every exception class inherits from ``Exception`` (directly or
indirectly). Having one base class lets callers catch *all* calculator
problems with a single ``except CalculatorError`` block.
"""


class CalculatorError(Exception):
    """Base class for every error raised by the calculator."""


class DivisionByZeroError(CalculatorError):
    """Raised when an operation would divide by zero."""


class InvalidInputError(CalculatorError):
    """Raised when an operand is not allowed for an operation."""


class UnknownOperationError(CalculatorError):
    """Raised when an operation key is not registered."""
