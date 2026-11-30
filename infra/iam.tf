resource "aws_iam_role" "lambda_exec" {
  name = "${var.project_name}-ws-lambda-exec"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "lambda_basic_logs" {
  role       = aws_iam_role.lambda_exec.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

# Mínimo necessário: registrar e remover conexões na tabela do canal.
data "aws_iam_policy_document" "ws_connections_rw" {
  statement {
    actions   = ["dynamodb:PutItem", "dynamodb:DeleteItem"]
    resources = [aws_dynamodb_table.ws_connections.arn]
  }
}

resource "aws_iam_role_policy" "ws_connections_rw" {
  name   = "${var.project_name}-ws-connections-rw"
  role   = aws_iam_role.lambda_exec.id
  policy = data.aws_iam_policy_document.ws_connections_rw.json
}
