"""Calculator package.

This file turns the folder into a *package* (like a Java package).
Code that runs `import calculator` executes this file first.

The imports below let other code write
    from calculator import Calculator
instead of
    from calculator.engine import Calculator
"""

from calculator.engine import Calculator, Operation, format_number
from calculator.exceptions import (
    CalculatorError,
    DivisionByZeroError,
    InvalidInputError,
    UnknownOperationError,
)

# __all__ lists the public names of the package (like `public` in Java).
__all__ = [
    "Calculator",
    "Operation",
    "format_number",
    "CalculatorError",
    "DivisionByZeroError",
    "InvalidInputError",
    "UnknownOperationError",
]
