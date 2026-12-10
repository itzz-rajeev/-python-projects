"""HTTP middleware: code that wraps EVERY request.

    client -> [middleware: before] -> endpoint -> [middleware: after] -> client

This one:
  1. gives each request an ID (or reuses a safe one sent by the client),
  2. times the request,
  3. adds both as response headers and writes one log line.

With a request ID in every log line and response, a user can report
"request abc123 failed" and you can find exactly that request in the logs.

Java comparison: a Servlet Filter / Spring OncePerRequestFilter.
"""

import logging
import re
import time
from collections.abc import Awaitable, Callable
from uuid import uuid4

from fastapi import Request, Response

logger = logging.getLogger("app")

# Only accept short, plain IDs from clients, so nobody can inject fake log lines.
_SAFE_REQUEST_ID = re.compile(r"^[A-Za-z0-9-]{1,64}$")

CallNext = Callable[[Request], Awaitable[Response]]


# `async def`: middleware runs on the event loop and must await call_next().
async def request_context_middleware(request: Request, call_next: CallNext) -> Response:
    incoming_id = request.headers.get("X-Request-ID", "")
    request_id = incoming_id if _SAFE_REQUEST_ID.match(incoming_id) else uuid4().hex

    start = time.perf_counter()  # high-resolution timer, for measuring durations
    response = await call_next(request)  # runs the rest of the app
    duration_ms = (time.perf_counter() - start) * 1000

    response.headers["X-Request-ID"] = request_id
    response.headers["X-Process-Time-Ms"] = f"{duration_ms:.1f}"
    # Note: only method + path are logged. Query strings and headers can
    # contain tokens or personal data.
    logger.info(
        "%s %s -> %d (%.1f ms) [%s]",
        request.method,
        request.url.path,
        response.status_code,
        duration_ms,
        request_id,
    )
    return response
