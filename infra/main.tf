terraform {
  required_version = ">= 1.17"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    archive = {
      source  = "hashicorp/archive"
      version = "~> 2.4"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }

  # Backend local por ora; o estado remoto (S3 + lock DynamoDB) chega na
  # change de infra (ECS/ALB), que importará este módulo.
}

provider "aws" {
  region = var.aws_region
}
