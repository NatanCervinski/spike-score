variable "aws_region" {
  description = "Região AWS do canal WebSocket (API Gateway, Lambdas e DynamoDB)"
  type        = string
  default     = "us-east-1"
}

variable "project_name" {
  description = "Prefixo dos recursos criados por este módulo"
  type        = string
  default     = "spikescore"
}

variable "connection_ttl_seconds" {
  description = "Tempo de vida do registro de conexão no DynamoDB (folga sobre o teto de 2h do API Gateway WS)"
  type        = number
  default     = 21600 # 6h
}
