# Project 1: Calculator - Learning Guide

Read the files in this order. For each one, read the guide section first,
then the code, then do the exercise **without looking at the answer code**.

## How to run

```powershell
cd $HOME\python-projects\calculator
.\venv\Scripts\Activate.ps1      # prompt now starts with (venv)
python main.py                   # run the app
pytest                           # run the 33 tests
pytest -v                        # same, but list every test name
```

If activation fails with "running scripts is disabled":
`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`

## Architecture

```
calculator/                 <- project folder
├── main.py                 <- UI: menu, input(), print()      (Controller)
├── calculator/             <- package (folder with __init__.py)
│   ├── __init__.py         <- package's public API
│   ├── engine.py           <- Calculator + Operation classes  (Service)
│   ├── operations.py       <- pure math functions             (Utility)
│   └── exceptions.py       <- custom exception hierarchy
├── tests/                  <- pytest tests                    (JUnit)
├── pyproject.toml          <- pytest config
└── requirements.txt        <- dependencies                    (pom.xml)
```

Flow for "2 + 3":
`main.py reads "1", 2, 3 -> Calculator.calculate("add", [2.0, 3.0]) -> operations.add(2.0, 3.0) -> 5.0 -> history -> main.py prints "2 + 3 = 5"`

Rule: **only main.py talks to the user.** The package never calls `print`
or `input`. That is why it can be tested, and why in Project 3 we could put a
FastAPI endpoint in front of the same `Calculator` class without changing it.

---

## 1. exceptions.py: exception hierarchy

| Python | Java |
|---|---|
| `class CalculatorError(Exception):` | `class CalculatorError extends Exception` |
| `raise X("msg")` | `throw new X("msg")` |
| `try: ... except X as e:` | `try { ... } catch (X e)` |

- A class body can't be empty, so the docstring alone fills it (`pass` also works).
- Python has no checked exceptions and no `throws` clause.

**Exercise:** Why does `main.py` catch `CalculatorError` and not each
subclass? What would happen if a new `OverflowCalculatorError` were added?

## 2. operations.py: functions, types, validation

| Concept | Line | Java equivalent |
|---|---|---|
| `def add(a: float, b: float) -> float:` | function with type hints | `static double add(double a, double b)` |
| `a / b` always returns a float | `7 / 2 == 3.5` | Java gives `3` for ints; Python's `//` gives `3` |
| `a % b`, `base ** exponent` | modulus, power | `%`, `Math.pow` |
| `import math` / `math.sqrt` | standard library module | `Math.sqrt` |
| `float(x).is_integer()` | is 5.0 a whole number? | `x % 1 == 0` |
| `raise ... from None` | hide original traceback | wrap exception |
| f-string `f"at most {MAX}"` | string formatting | `String.format` |
| `MAX_FACTORIAL_INPUT = 1000` | constant by naming convention | `static final` |

Edge cases handled (each caught by a test):
- `divide(1, 0)` and `modulus(1, 0)`: division by zero
- `power(-8, 0.5)`: Python would return a *complex number* here
- `power(0, -1)`: actually 1/0
- `power(10.0, 400)`: `OverflowError`
- `factorial(2.5)`, `factorial(-1)`, `factorial(1001)`

**Exercise:** Add `cube_root(value)`. Hint: it must work for negatives,
so `value ** (1/3)` alone won't work. Try it and see why.

## 3. engine.py: classes, dicts, lists

**Classes**
```python
class Operation:
    def __init__(self, name: str, ...) -> None:   # constructor
        self.name = name                          # field, created on assignment
```
- `__init__` = constructor. `self` = `this`, but it must be written explicitly
  as the first parameter of every method.
- Fields are not declared up front; assigning `self.name` creates the field.
- No `private` keyword. By convention `_name` means "internal, don't touch".

**Decorator `@property`**
A decorator is a function that wraps another function and changes how it
behaves. `@property` turns `operand_count()` into something you read like a
field: `op.operand_count`. Spring's `@GetMapping` looks similar, but Python
decorators are plain functions, not metadata. FastAPI uses
`@app.get("/tasks")` the same way in Project 3.

**Functions are values**
`operations.add` (no parentheses) is the function itself, stored in a field
like a Java `BiFunction` or method reference. `operation.function(*operands)`
calls it. The `*` unpacks a list into separate arguments:
`f(*[2, 3])` is the same as `f(2, 3)`.

**Dictionaries and lists**
| Python | Java |
|---|---|
| `{"add": op}` | `Map.of("add", op)` / `HashMap` |
| `d.get(key)` -> `None` if missing | `map.get(key)` -> `null` |
| `d[key]` -> `KeyError` if missing | - |
| `[]`, `.append(x)`, `.clear()`, `len(x)` | `ArrayList`, `add`, `clear`, `size()` |
| `dict[str, Operation]` (type hint) | `Map<String, Operation>` |

Dicts remember insertion order, which is why the menu order is stable.

**List comprehension** (used in `describe` and `main.py`)
```python
formatted = [format_number(n) for n in operands]
# same as:
formatted = []
for n in operands:
    formatted.append(format_number(n))
```
Java equivalent: `operands.stream().map(this::formatNumber).toList()`.

**Dry run of `calculate("divide", [1.0, 0.0])`**
1. `self.operations.get("divide")` -> Operation(Divide)
2. `len([1.0, 0.0]) == 2` -> OK
3. `operations.divide(1.0, 0.0)` -> raises `DivisionByZeroError`
4. The exception jumps out of `calculate`, so `history.append` is **never reached**
5. `main.py`'s `except CalculatorError` prints `Error: Cannot divide by zero.`

**Exercise:** Add a `last_result` feature: store the last result in the
`Calculator` and let the user type `ans` instead of a number. (It touches
both engine.py and `read_number` in main.py.)

## 4. `__init__.py`: packages and imports

- Folder + `__init__.py` = package. Each `.py` file = module.
- `from calculator import Calculator` works because `__init__.py`
  re-exports it. Without that, you'd write `from calculator.engine import Calculator`.
- `__all__` = list of public names.

**Exercise:** In a Python shell (`python`), run `import calculator` then
`dir(calculator)`. What do you see?

## 5. main.py: input, loops, match

| Concept | Where |
|---|---|
| `input()` always returns `str` | `read_number` |
| `float("abc")` raises `ValueError` | `read_number` (`NumberFormatException` in Java) |
| `while True` + `continue` / `return` / `break` | retry loop, menu loop |
| `.strip().lower()` | method chaining on strings |
| `enumerate(items, start=1)` | numbered menu |
| `if not calculator.history:` | empty list is "falsy" |
| `match / case / case _` | Java `switch` with `default` |
| `case _ if ...:` | a "guard" condition on a case |
| `if __name__ == "__main__":` | runs only when executed directly; Java `main` |
| `except (KeyboardInterrupt, EOFError)` | Ctrl+C exits cleanly |

**Truthiness:** `0`, `0.0`, `""`, `[]`, `{}`, `None` are all treated as False.

**Exercise:** Add a menu option `s. Save history` that writes the history to
`history.txt`. Look up `open()` and `with` (preview of Project 5).

## 6. tests/: pytest

| pytest | JUnit |
|---|---|
| function named `test_*` | `@Test` |
| `assert x == y` | `assertEquals(y, x)` |
| `with pytest.raises(E):` | `assertThrows(E.class, ...)` |
| `@pytest.fixture` | `@BeforeEach` |
| `@pytest.mark.parametrize` | `@ParameterizedTest` |

`0.1 + 0.2 != 0.3` in floating point (same as Java's `double`), so
`test_float_addition_is_approximate` uses `math.isclose`.

**Exercise:** Write tests for the features you add in the exercises above.

---

## Interview questions (answer without looking at the code)

1. What does `input()` return if the user types `42`? How do you get a number?
2. Difference between `/` and `//` in Python? What does Java do for `7 / 2`?
3. What is `self`? How is it different from Java's `this`?
4. What is a decorator? Explain `@property`.
5. `d[key]` vs `d.get(key)`: what is the difference?
6. Why does a failed calculation not appear in history? Walk through it.
7. Why is there a base `CalculatorError` class?
8. What does `if __name__ == "__main__":` do and why does it matter?
9. What makes a folder a package? What does `__init__.py` do here?
10. Why do the math functions never call `print`? What would break if they did?
11. Rewrite `[x * 2 for x in nums if x > 0]` as a normal loop.
12. Why does `0.1 + 0.2 == 0.3` return `False`?
13. What is a virtual environment and why use one?

## Progress checklist

- [ ] Ran the app and the tests
- [ ] Read all files with this guide
- [ ] Exercise: cube_root
- [ ] Exercise: `ans` / last_result
- [ ] Exercise: save history
- [ ] Tests for my additions
- [ ] Answered the interview questions out loud
