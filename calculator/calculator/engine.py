"""The Calculator class: looks up operations, runs them, and keeps history.

Java comparison: this is the "service" layer. main.py (the "controller")
talks only to this class, never to operations.py directly.
"""

from collections.abc import Callable

from calculator import operations
from calculator.exceptions import InvalidInputError, UnknownOperationError

# A type alias: "any function that takes some numbers and returns a number".
MathFunction = Callable[..., float]


def format_number(value: float) -> str:
    """Show numbers nicely: 5.0 -> '5', 0.1 + 0.2 -> '0.3'."""
    if isinstance(value, int):
        return str(value)
    if value.is_integer() and abs(value) < 1e15:
        return str(int(value))
    # 'g' = general format, 10 significant digits. Hides float noise like
    # 0.30000000000000004 (floats work the same way as Java's double).
    return f"{value:.10g}"


class Operation:
    """Describes one calculator operation.

    Java comparison: a small immutable value class with a constructor.
    `self` is Python's `this`, but you must write it explicitly.
    """

    def __init__(
        self,
        name: str,
        function: MathFunction,
        operand_labels: list[str],
        template: str,
    ) -> None:
        self.name = name
        self.function = function
        self.operand_labels = operand_labels
        self.template = template  # e.g. "{0} + {1}"

    @property
    def operand_count(self) -> int:
        """How many numbers this operation needs.

        @property is a decorator: it lets you read this method like a field,
        `operation.operand_count`, with no parentheses (like a Java getter).
        """
        return len(self.operand_labels)

    def describe(self, operands: list[float], result: float) -> str:
        """Build a readable line such as '2 + 3 = 5'."""
        formatted = [format_number(number) for number in operands]
        # *formatted "unpacks" the list into separate arguments.
        return f"{self.template.format(*formatted)} = {format_number(result)}"


class Calculator:
    def __init__(self) -> None:
        # Dictionaries keep insertion order, so the menu order is this order.
        two_numbers = ["First number", "Second number"]
        division_inputs = ["Dividend", "Divisor"]

        # Functions are objects in Python: `operations.add` (no parentheses)
        # passes the function itself, like a Java method reference Math::add.
        self.operations: dict[str, Operation] = {
            "add": Operation("Add", operations.add, two_numbers, "{0} + {1}"),
            "subtract": Operation(
                "Subtract", operations.subtract, two_numbers, "{0} - {1}"
            ),
            "multiply": Operation(
                "Multiply", operations.multiply, two_numbers, "{0} × {1}"
            ),
            "divide": Operation(
                "Divide", operations.divide, division_inputs, "{0} ÷ {1}"
            ),
            "power": Operation(
                "Power", operations.power, ["Base", "Exponent"], "{0} ^ {1}"
            ),
            "square_root": Operation(
                "Square root", operations.square_root, ["Number"], "√{0}"
            ),
            "modulus": Operation(
                "Modulus", operations.modulus, division_inputs, "{0} mod {1}"
            ),
            "percentage": Operation(
                "Percentage",
                operations.percentage,
                ["Percent", "Of value"],
                "{0}% of {1}",
            ),
            "factorial": Operation(
                "Factorial", operations.factorial, ["Number"], "{0}!"
            ),
        }
        self.history: list[str] = []

    def calculate(self, operation_key: str, operands: list[float]) -> float:
        """Run an operation, save it to history, and return the result.

        Raises a CalculatorError subclass if anything is wrong.
        """
        operation = self.operations.get(operation_key)  # returns None if missing
        if operation is None:
            raise UnknownOperationError(f"Unknown operation: '{operation_key}'.")

        if len(operands) != operation.operand_count:
            raise InvalidInputError(
                f"{operation.name} needs {operation.operand_count} number(s), "
                f"got {len(operands)}."
            )

        result = operation.function(*operands)
        self.history.append(operation.describe(operands, result))
        return result

    def clear_history(self) -> None:
        self.history.clear()
