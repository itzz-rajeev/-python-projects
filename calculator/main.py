"""Command-line entry point for the calculator.

This file only handles input and output (like a Controller).
All the math lives in the `calculator` package.

Run with:  python main.py
"""

import math

from calculator import Calculator, CalculatorError


def read_number(prompt: str) -> float:
    """Keep asking until the user types a valid, finite number."""
    while True:
        raw_text = input(prompt).strip()
        try:
            number = float(raw_text)  # like Double.parseDouble(...)
        except ValueError:  # like catch (NumberFormatException e)
            print(f"  '{raw_text}' is not a valid number. Try again.")
            continue
        if not math.isfinite(number):  # float() also accepts "inf" and "nan"
            print("  Please enter a finite number.")
            continue
        return number


def show_menu(calculator: Calculator) -> None:
    print("\n=== Python Calculator ===")
    # enumerate gives (index, item) pairs, like a Java for-loop with a counter.
    for number, operation in enumerate(calculator.operations.values(), start=1):
        print(f"  {number}. {operation.name}")
    print("  h. Show history")
    print("  c. Clear history")
    print("  q. Quit")


def show_history(calculator: Calculator) -> None:
    if not calculator.history:  # an empty list counts as False
        print("  No calculations yet.")
        return
    print("  --- History ---")
    for number, entry in enumerate(calculator.history, start=1):
        print(f"  {number}. {entry}")


def run_operation(calculator: Calculator, operation_key: str) -> None:
    operation = calculator.operations[operation_key]
    # List comprehension: builds a list in one line. Equivalent loop:
    #   operands = []
    #   for label in operation.operand_labels:
    #       operands.append(read_number(f"  {label}: "))
    operands = [read_number(f"  {label}: ") for label in operation.operand_labels]
    try:
        result = calculator.calculate(operation_key, operands)
    except CalculatorError as error:
        print(f"  Error: {error}")
        return
    print(f"  Result: {operation.describe(operands, result)}")


def main() -> None:
    calculator = Calculator()
    operation_keys = list(calculator.operations.keys())

    while True:
        show_menu(calculator)
        choice = input("Choose an option: ").strip().lower()

        # match/case is Python's version of Java's switch (Python 3.10+).
        match choice:
            case "q":
                print("Goodbye!")
                break
            case "h":
                show_history(calculator)
            case "c":
                calculator.clear_history()
                print("  History cleared.")
            case _ if choice.isdigit() and 1 <= int(choice) <= len(operation_keys):
                run_operation(calculator, operation_keys[int(choice) - 1])
            case _:  # "_" is the default branch
                print(f"  '{choice}' is not a valid option.")


# This block runs only when you execute `python main.py` directly,
# not when another file imports main.py. It plays the role of Java's
# `public static void main(String[] args)`.
if __name__ == "__main__":
    try:
        main()
    except (KeyboardInterrupt, EOFError):  # Ctrl+C or Ctrl+Z
        print("\nGoodbye!")
