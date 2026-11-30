import os

import boto3
from botocore.exceptions import ClientError

TABLE_NAME = os.environ.get("TABLE_NAME", "")


def _table():
    return boto3.resource("dynamodb").Table(TABLE_NAME)


def handler(event, context):
    connection_id = event["requestContext"]["connectionId"]
    try:
        _table().delete_item(Key={"connectionId": connection_id})
    except ClientError:
        pass  # $disconnect é best-effort; o API Gateway ignora a resposta

    return {"statusCode": 200}
