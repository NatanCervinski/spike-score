# Segredos gerados pelo Terraform e guardados no Secrets Manager — nunca em
# texto no repo, no state visível ou na task definition (que só referencia ARNs).

resource "random_password" "db" {
  length  = 32
  special = false # vai em env var separada; sem especiais evita escaping em qualquer caminho
}

resource "random_password" "pin_pepper" {
  length  = 48
  special = false
}

# valor do header que a CloudFront envia ao ALB (X-Origin-Verify)
resource "random_password" "origin_verify" {
  length  = 32
  special = false
}

# JSON {username,password}: o mesmo secret configura o RDS e é injetado na
# task por chave (arn:...::username:: / arn:...::password::)
resource "aws_secretsmanager_secret" "db" {
  name = "${var.project_name}/db"
  # ciclo demo: destroy apaga na hora (sem a janela padrão de 7 dias que
  # bloquearia o re-apply seguinte)
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "db" {
  secret_id = aws_secretsmanager_secret.db.id
  secret_string = jsonencode({
    username = "spikescore"
    password = random_password.db.result
  })
}

resource "aws_secretsmanager_secret" "pin_pepper" {
  name                    = "${var.project_name}/pin-pepper"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "pin_pepper" {
  secret_id     = aws_secretsmanager_secret.pin_pepper.id
  secret_string = random_password.pin_pepper.result
}
