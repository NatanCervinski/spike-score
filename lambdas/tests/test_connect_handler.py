import time
from unittest.mock import MagicMock

from conftest import load_handler_module

connect_handler = load_handler_module("connect", "connect_handler")


def make_event(connection_id="conn-1", spectator_code="SPEC1234"):
    return {
        "requestContext": {"connectionId": connection_id},
        "queryStringParameters": {"spectatorCode": spectator_code} if spectator_code else None,
    }


def test_returns_200_and_registers_connection_with_ttl(monkeypatch):
    table = MagicMock()
    monkeypatch.setattr(connect_handler, "_table", lambda: table)
    monkeypatch.setattr(connect_handler, "TTL_SECONDS", 21600)
    before = int(time.time())

    result = connect_handler.handler(make_event(), None)

    assert result == {"statusCode": 200, "body": "Connected"}
    item = table.put_item.call_args.kwargs["Item"]
    assert item["connectionId"] == "conn-1"
    assert item["spectatorCode"] == "SPEC1234"
    assert before + 21600 <= item["expiresAt"] <= int(time.time()) + 21600


def test_returns_400_when_spectator_code_missing(monkeypatch):
    table = MagicMock()
    monkeypatch.setattr(connect_handler, "_table", lambda: table)

    result = connect_handler.handler(make_event(spectator_code=None), None)

    assert result == {"statusCode": 400, "body": "Missing spectatorCode"}
    table.put_item.assert_not_called()


def test_unknown_spectator_code_is_still_registered(monkeypatch):
    # Decisão de design: o handshake não valida o código; o registro órfão
    # nunca recebe fan-out e expira pelo TTL.
    table = MagicMock()
    monkeypatch.setattr(connect_handler, "_table", lambda: table)

    result = connect_handler.handler(make_event(spectator_code="NaoExiste"), None)

    assert result["statusCode"] == 200
    assert table.put_item.call_args.kwargs["Item"]["spectatorCode"] == "NaoExiste"
