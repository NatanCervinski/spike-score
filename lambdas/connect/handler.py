import os
import time

import boto3

TABLE_NAME = os.environ.get("TABLE_NAME", "")
TTL_SECONDS = int(os.environ.get("CONNECTION_TTL_SECONDS", str(6 * 60 * 60)))


def _table():
    return boto3.resource("dynamodb").Table(TABLE_NAME)


def handler(event, context):
    connection_id = event["requestContext"]["connectionId"]
    query = event.get("queryStringParameters") or {}
    spectator_code = query.get("spectatorCode")

    if not spectator_code:
        return {"statusCode": 400, "body": "Missing spectatorCode"}

    # Falha aqui (DynamoDB indisponível) propaga e o API Gateway rejeita o
    # handshake — preferível a aceitar uma conexão que nunca receberia nada.
    # Código inválido NÃO é validado: o registro órfão expira pelo TTL.
    _table().put_item(
        Item={
            "connectionId": connection_id,
            "spectatorCode": spectator_code,
            "expiresAt": int(time.time()) + TTL_SECONDS,
        }
    )

    # Qualquer não-2xx faz o API Gateway rejeitar o handshake do $connect.
    return {"statusCode": 200, "body": "Connected"}
