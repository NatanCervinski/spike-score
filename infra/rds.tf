variable "db_engine_version" {
  # alvo do projeto é PG 19, mas o RDS ainda não o oferecia em 30/11/2026
  # (verificado com describe-db-engine-versions) — fallback 18 registrado
  # no design; subir para 19 quando o RDS suportar é só trocar o default
  description = "Versão do engine Postgres no RDS"
  type        = string
  default     = "18"
}

resource "aws_db_subnet_group" "main" {
  name       = "${var.project_name}-db"
  subnet_ids = aws_subnet.private[*].id
}

resource "aws_db_instance" "main" {
  identifier     = "${var.project_name}-db"
  engine         = "postgres"
  engine_version = var.db_engine_version
  instance_class = "db.t4g.micro" # free tier 12 meses

  allocated_storage = 20
  storage_type      = "gp3"

  db_name  = "spikescore"
  username = "spikescore"
  password = random_password.db.result

  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.rds.id]
  publicly_accessible    = false
  multi_az               = false # decisão de custo do design; evolução documentada

  backup_retention_period = 1
  skip_final_snapshot     = true # ciclo demo destrói sem snapshot órfão
  deletion_protection     = false
}
