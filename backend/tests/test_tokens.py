"""El token de sesión solo vale si está vigente y firmado con la clave propia."""

from datetime import timedelta

import jwt

from app.core.security import create_access_token, decode_token


def test_valid_token_keeps_its_user():
    assert decode_token(create_access_token({"sub": "7"}))["sub"] == "7"


def test_expired_token_is_rejected():
    assert decode_token(create_access_token({"sub": "7"}, timedelta(hours=-24))) is None


def test_token_signed_with_another_key_is_rejected():
    assert decode_token(jwt.encode({"sub": "7"}, "x" * 32, algorithm="HS256")) is None


def test_unsigned_token_is_rejected():
    assert decode_token(jwt.encode({"sub": "7"}, None, algorithm="none")) is None


def test_malformed_token_is_rejected():
    assert decode_token("no-es-un-token") is None
