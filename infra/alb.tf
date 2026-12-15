# O ALB não é público de verdade: o SG só aceita a faixa da CloudFront e o
# listener só encaminha com o header X-Origin-Verify (403 no resto). HTTPS
# termina na distribuição — ver design.md (evolução: domínio + ACM).

resource "aws_lb" "main" {
  name               = "${var.project_name}-alb"
  load_balancer_type = "application"
  security_groups    = [aws_security_group.alb.id]
  subnets            = aws_subnet.public[*].id
}

# Blue/green: o CodeDeploy mantém dois target groups e troca o conjunto na
# virada (design D3). O "blue" é o TG original — o bloco moved preserva o
# endereço no state sem recriar o recurso.
moved {
  from = aws_lb_target_group.backend
  to   = aws_lb_target_group.backend_blue
}

resource "aws_lb_target_group" "backend_blue" {
  name        = "${var.project_name}-backend"
  port        = 8080
  protocol    = "HTTP"
  vpc_id      = aws_vpc.main.id
  target_type = "ip" # Fargate usa awsvpc (IP por task)

  health_check {
    path                = "/actuator/health"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }
}

resource "aws_lb_target_group" "backend_green" {
  name        = "${var.project_name}-backend-green"
  port        = 8080
  protocol    = "HTTP"
  vpc_id      = aws_vpc.main.id
  target_type = "ip"

  health_check {
    path                = "/actuator/health"
    matcher             = "200"
    interval            = 30
    timeout             = 5
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }
}

resource "aws_lb_listener" "http" {
  load_balancer_arn = aws_lb.main.arn
  port              = 80
  protocol          = "HTTP"

  # sem o header de origem verificado, nada passa
  default_action {
    type = "fixed-response"

    fixed_response {
      content_type = "text/plain"
      message_body = "Forbidden"
      status_code  = "403"
    }
  }
}

resource "aws_lb_listener_rule" "from_cloudfront" {
  listener_arn = aws_lb_listener.http.arn
  priority     = 100

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.backend_blue.arn
  }

  condition {
    http_header {
      http_header_name = "X-Origin-Verify"
      values           = [random_password.origin_verify.result]
    }
  }

  # ação forward aponta para blue ou green conforme a última virada do
  # CodeDeploy — o Terraform só define o alvo inicial no bootstrap
  lifecycle {
    ignore_changes = [action]
  }
}

# Listener de teste do blue/green (porta 8080): existe para o ALB health-checar
# os targets green continuamente. A API do CodeDeploy exige test_traffic_route
# distinto de prod_traffic_route, e sem regra/listener o green fica 'unused'.
# O SG do ALB só libera a porta 80 — nem a CloudFront alcança esta porta.
resource "aws_lb_listener" "test" {
  load_balancer_arn = aws_lb.main.arn
  port              = 8080
  protocol          = "HTTP"

  default_action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.backend_green.arn
  }
}
