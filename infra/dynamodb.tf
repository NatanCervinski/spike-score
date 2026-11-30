# Registro de conexões do canal em tempo real. Efêmero e alto-churn:
# as lambdas escrevem no $connect/$disconnect, o backend consulta o GSI
# pelo código de espectador na hora do fan-out. TTL limpa órfãs.
resource "aws_dynamodb_table" "ws_connections" {
  name         = "${var.project_name}-ws-connections"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "connectionId"

  attribute {
    name = "connectionId"
    type = "S"
  }

  attribute {
    name = "spectatorCode"
    type = "S"
  }

  global_secondary_index {
    name            = "spectatorCode-index"
    projection_type = "ALL"

    key_schema {
      attribute_name = "spectatorCode"
      key_type       = "HASH"
    }
  }

  ttl {
    attribute_name = "expiresAt"
    enabled        = true
  }
}
