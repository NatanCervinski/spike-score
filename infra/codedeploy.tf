# Blue/green do backend via CodeDeploy (design D3): a versão nova sobe no TG
# green, o tráfego só vira após health check, e a versão antiga fica 5 min de
# bake para rollback rápido. Falha de saúde reverte sozinha.

resource "aws_codedeploy_app" "backend" {
  name             = "${var.project_name}-backend"
  compute_platform = "ECS"
}

resource "aws_iam_role" "codedeploy" {
  name = "${var.project_name}-codedeploy"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "codedeploy.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "codedeploy_ecs" {
  role = aws_iam_role.codedeploy.name
  # exceção de path: esta policy fica na raiz, sem o prefixo service-role/
  policy_arn = "arn:aws:iam::aws:policy/AWSCodeDeployRoleForECS"
}

resource "aws_codedeploy_deployment_group" "backend" {
  app_name               = aws_codedeploy_app.backend.name
  deployment_group_name  = "${var.project_name}-backend-dg"
  service_role_arn       = aws_iam_role.codedeploy.arn
  deployment_config_name = "CodeDeployDefault.ECSAllAtOnce"

  auto_rollback_configuration {
    enabled = true
    events  = ["DEPLOYMENT_FAILURE", "DEPLOYMENT_STOP_ON_REQUEST"]
  }

  # CONTINUE_DEPLOYMENT = virada automática assim que o green está pronto.
  # STOP_DEPLOYMENT + waitTimeInMinutes transforma o Ready num gate MANUAL
  # (espera continue-deployment por N min antes de abortar — visto na prática).
  # O green já chega saudável porque o listener de teste (8080) health-checa
  # o TG green desde o registro do target.
  blue_green_deployment_config {
    deployment_ready_option {
      action_on_timeout = "CONTINUE_DEPLOYMENT"
    }

    terminate_blue_instances_on_deployment_success {
      action                           = "TERMINATE"
      termination_wait_time_in_minutes = 5 # bake: janela de rollback rápido
    }
  }

  deployment_style {
    deployment_option = "WITH_TRAFFIC_CONTROL"
    deployment_type   = "BLUE_GREEN"
  }

  ecs_service {
    cluster_name = aws_ecs_cluster.main.name
    service_name = aws_ecs_service.backend.name
  }

  load_balancer_info {
    target_group_pair_info {
      prod_traffic_route {
        listener_arns = [aws_lb_listener.http.arn]
      }
      test_traffic_route {
        listener_arns = [aws_lb_listener.test.arn]
      }
      # convenção do provider: primeiro target_group = produção (blue),
      # segundo = replacement (green)
      target_group {
        name = aws_lb_target_group.backend_blue.name
      }
      target_group {
        name = aws_lb_target_group.backend_green.name
      }
    }
  }

  # O CodeDeploy INVERTE o par (blue↔green) no próprio deployment group a
  # cada virada bem-sucedida. Se o Terraform reaplicar (blue, green) quando o
  # service já está no green, o próximo deploy aborta com
  # ELASTIC_LOAD_BALANCING_INVALID ("Primary taskset target group must be
  # behind listener"). Aqui o par só é seed no bootstrap.
  lifecycle {
    ignore_changes = [load_balancer_info]
  }
}
