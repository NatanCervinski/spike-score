variable "backend_image_tag" {
  description = "Tag inicial da imagem do backend (bootstrap; no fluxo normal o CI registra as revisões seguintes — design D4 da change cicd-pipeline)"
  type        = string
  default     = "latest"
}

data "aws_caller_identity" "current" {}

resource "aws_ecs_cluster" "main" {
  name = var.project_name
}

resource "aws_cloudwatch_log_group" "backend" {
  name              = "/ecs/${var.project_name}-backend"
  retention_in_days = 7
}

# ---------- execution role: o que o ECS faz para subir a task ----------

resource "aws_iam_role" "task_execution" {
  name = "${var.project_name}-task-execution"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "ecs-tasks.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "task_execution" {
  role       = aws_iam_role.task_execution.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

resource "aws_iam_role_policy" "task_execution_secrets" {
  name = "${var.project_name}-read-secrets"
  role = aws_iam_role.task_execution.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = ["secretsmanager:GetSecretValue"]
      Resource = [aws_secretsmanager_secret.db.arn, aws_secretsmanager_secret.pin_pepper.arn]
    }]
  })
}

# ---------- task role: o que o código da aplicação faz na AWS (mínimo) ----------

resource "aws_iam_role" "task" {
  name = "${var.project_name}-task"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "ecs-tasks.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy" "task_realtime" {
  name = "${var.project_name}-realtime-broadcast"
  role = aws_iam_role.task.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["execute-api:ManageConnections"]
        Resource = "arn:aws:execute-api:${var.aws_region}:${data.aws_caller_identity.current.account_id}:${aws_apigatewayv2_api.ws.id}/${aws_apigatewayv2_stage.prod.name}/POST/@connections/*"
      },
      {
        Effect   = "Allow"
        Action   = ["dynamodb:Query", "dynamodb:DeleteItem"]
        Resource = [aws_dynamodb_table.ws_connections.arn, "${aws_dynamodb_table.ws_connections.arn}/index/*"]
      }
    ]
  })
}

# ---------- task definition e service ----------

resource "aws_ecs_task_definition" "backend" {
  family                   = "${var.project_name}-backend"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = aws_iam_role.task_execution.arn
  task_role_arn            = aws_iam_role.task.arn

  container_definitions = jsonencode([{
    name  = "backend"
    image = "${aws_ecr_repository.backend.repository_url}:${var.backend_image_tag}"

    portMappings = [{ containerPort = 8080, protocol = "tcp" }]

    # configuração não-sensível (relaxed binding do Spring mapeia para as properties)
    environment = [
      { name = "SPRING_DATASOURCE_URL", value = "jdbc:postgresql://${aws_db_instance.main.address}:5432/spikescore" },
      { name = "AWS_REGION", value = var.aws_region },
      { name = "SPIKESCORE_REALTIME_ENDPOINT", value = "https://${aws_apigatewayv2_api.ws.id}.execute-api.${var.aws_region}.amazonaws.com/${aws_apigatewayv2_stage.prod.name}" },
      { name = "SPIKESCORE_CONNECTIONS_TABLE", value = aws_dynamodb_table.ws_connections.name },
    ]

    # sensível: somente referências a ARNs do Secrets Manager
    secrets = [
      { name = "SPRING_DATASOURCE_USERNAME", valueFrom = "${aws_secretsmanager_secret.db.arn}:username::" },
      { name = "SPRING_DATASOURCE_PASSWORD", valueFrom = "${aws_secretsmanager_secret.db.arn}:password::" },
      { name = "SPIKESCORE_PIN_PEPPER", valueFrom = aws_secretsmanager_secret.pin_pepper.arn },
    ]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.backend.name
        awslogs-region        = var.aws_region
        awslogs-stream-prefix = "backend"
      }
    }
  }])
}

resource "aws_ecs_service" "backend" {
  name            = "${var.project_name}-backend"
  cluster         = aws_ecs_cluster.main.id
  task_definition = aws_ecs_task_definition.backend.arn
  desired_count   = 1
  launch_type     = "FARGATE"

  # blue/green é do CodeDeploy (infra/codedeploy.tf); o circuit breaker é
  # exclusivo do controller ECS e sai junto com a troca de controller
  deployment_controller {
    type = "CODE_DEPLOY"
  }

  # o CI registra revisões novas da task definition a cada deploy (design D4)
  # e o CodeDeploy troca o target group do service a cada virada blue/green —
  # os dois saem do controle do Terraform
  lifecycle {
    ignore_changes = [task_definition, load_balancer]
  }

  network_configuration {
    subnets          = aws_subnet.private[*].id
    security_groups  = [aws_security_group.tasks.id]
    assign_public_ip = false
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.backend_blue.arn
    container_name   = "backend"
    container_port   = 8080
  }

  depends_on = [aws_lb_listener_rule.from_cloudfront]
}
