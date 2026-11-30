from unittest.mock import MagicMock

from botocore.exceptions import ClientError

from conftest import load_handler_module

disconnect_handler = load_handler_module("disconnect", "disconnect_handler")


def make_event(connection_id="conn-1"):
    return {"requestContext": {"connectionId": connection_id}}


def test_deletes_connection_and_returns_200(monkeypatch):
    table = MagicMock()
    monkeypatch.setattr(disconnect_handler, "_table", lambda: table)

    result = disconnect_handler.handler(make_event(), None)

    assert result == {"statusCode": 200}
    table.delete_item.assert_called_once_with(Key={"connectionId": "conn-1"})


def test_swallows_dynamodb_errors_and_still_returns_200(monkeypatch):
    table = MagicMock()
    table.delete_item.side_effect = ClientError(
        {"Error": {"Code": "InternalServerError", "Message": "boom"}}, "DeleteItem"
    )
    monkeypatch.setattr(disconnect_handler, "_table", lambda: table)

    result = disconnect_handler.handler(make_event(), None)

    assert result == {"statusCode": 200}
