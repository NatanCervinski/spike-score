data "archive_file" "connect_zip" {
  type        = "zip"
  source_dir  = "${path.module}/../lambdas/connect"
  output_path = "${path.module}/build/connect.zip"
  excludes    = ["__pycache__/**"]
}

data "archive_file" "disconnect_zip" {
  type        = "zip"
  source_dir  = "${path.module}/../lambdas/disconnect"
  output_path = "${path.module}/build/disconnect.zip"
  excludes    = ["__pycache__/**"]
}

resource "aws_lambda_function" "connect" {
  function_name    = "${var.project_name}-ws-connect"
  runtime          = "python3.13"
  handler          = "handler.handler"
  role             = aws_iam_role.lambda_exec.arn
  filename         = data.archive_file.connect_zip.output_path
  source_code_hash = data.archive_file.connect_zip.output_base64sha256
  timeout          = 10

  environment {
    variables = {
      TABLE_NAME             = aws_dynamodb_table.ws_connections.name
      CONNECTION_TTL_SECONDS = tostring(var.connection_ttl_seconds)
    }
  }
}

resource "aws_lambda_function" "disconnect" {
  function_name    = "${var.project_name}-ws-disconnect"
  runtime          = "python3.13"
  handler          = "handler.handler"
  role             = aws_iam_role.lambda_exec.arn
  filename         = data.archive_file.disconnect_zip.output_path
  source_code_hash = data.archive_file.disconnect_zip.output_base64sha256
  timeout          = 10

  environment {
    variables = {
      TABLE_NAME = aws_dynamodb_table.ws_connections.name
    }
  }
}
