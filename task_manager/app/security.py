"""Password hashing and JSON Web Tokens.

PASSWORD HASHING
  A hash is a one-way function: easy to compute, practically impossible to
  reverse. We store hash(password) and, at login, compare
  hash(typed password) with the stored hash. If the database leaks, the
  attacker gets hashes, not passwords.
  Argon2 is deliberately SLOW and adds a random "salt", so hashing the same
  password twice gives different results, and guessing billions of
  passwords is too expensive.

JWT (JSON Web Token)
  After login we give the client a signed token:
      header.payload.signature      (each part base64url-encoded)
  payload = {"sub": "42", "exp": 1765300000, "iat": ...}
  The signature is made with JWT_SECRET_KEY. The client sends the token back
  on every request ("Authorization: Bearer <token>"); we check the
  signature and expiry, so no session table is needed (stateless auth).
  The payload is only ENCODED, not encrypted: anyone can read it at jwt.io.
  Never put secrets in it.
"""

from datetime import UTC, datetime, timedelta

import jwt
from pwdlib import PasswordHash

from app.config import Settings
from app.exceptions import AuthenticationError

_password_hash = PasswordHash.recommended()  # Argon2id with safe settings

# Used when a login email doesn't exist, so the response takes as long as a
# wrong password would. Otherwise attackers could time requests to discover
# which emails are registered ("user enumeration").
_DUMMY_HASH = _password_hash.hash("dummy-password-used-only-for-timing")


def hash_password(password: str) -> str:
    return _password_hash.hash(password)


def verify_password(password: str, hashed_password: str) -> bool:
    return _password_hash.verify(password, hashed_password)


def burn_password_check_time(password: str) -> None:
    """Spend the same time as a real check, for unknown emails."""
    _password_hash.verify(password, _DUMMY_HASH)


def create_access_token(
    subject: str, settings: Settings, expires_delta: timedelta | None = None
) -> str:
    """Create a signed JWT whose `sub` (subject) identifies the user."""
    now = datetime.now(UTC)
    expires_in = expires_delta or timedelta(minutes=settings.access_token_expire_minutes)
    payload = {"sub": subject, "iat": now, "exp": now + expires_in}
    return jwt.encode(payload, settings.jwt_secret_key, algorithm=settings.jwt_algorithm)


def decode_access_token(token: str, settings: Settings) -> str:
    """Verify the token and return its subject, or raise AuthenticationError."""
    try:
        payload = jwt.decode(
            token,
            settings.jwt_secret_key,
            # A LIST of accepted algorithms. Never let the token choose:
            # that is how the famous "alg: none" attack works.
            algorithms=[settings.jwt_algorithm],
            options={"require": ["exp", "sub"]},
        )
    except jwt.ExpiredSignatureError:
        raise AuthenticationError("Token has expired.") from None
    except jwt.InvalidTokenError:  # bad signature, malformed, missing claims...
        raise AuthenticationError("Could not validate credentials.") from None
    return str(payload["sub"])
