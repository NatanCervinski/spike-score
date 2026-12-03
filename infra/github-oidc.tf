# Autenticação do GitHub Actions na AWS via OIDC — sem access keys de longa
# duração. Duas roles com fronteiras distintas (design D1):
#   ci-read  → plan em PR (leitura), assumível de pull_request e da main
#   deploy   → apply + deploys, assumível SOMENTE da main

variable "github_repository" {
  description = "Repositório GitHub no formato org/repo (fronteira do trust OIDC)"
  type        = string
  default     = "NatanCervinski/spike-score"
}

# Desde 2025 o GitHub emite o sub no formato imutável
# repo:<owner>@<ownerId>/<repo>@<repoId>:<contexto> — imune a renomeação e
# recriação de repositório (gh api users/<owner> e repos/<owner>/<repo> → id)
variable "github_owner_id" {
  description = "ID numérico do dono do repositório (claim sub imutável do OIDC)"
  type        = string
  default     = "53199974"
}

variable "github_repository_id" {
  description = "ID numérico do repositório (claim sub imutável do OIDC)"
  type        = string
  default     = "1481429377"
}

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
  # thumbprint omitido: desde 2023 a AWS valida o certificado do GitHub pela
  # própria CA confiável, sem lista estática para manter
}

locals {
  repo_claim = "repo:${split("/", var.github_repository)[0]}@${var.github_owner_id}/${split("/", var.github_repository)[1]}@${var.github_repository_id}"
  ci_role_subjects = [
    "${local.repo_claim}:pull_request",
    "${local.repo_claim}:ref:refs/heads/main",
  ]
  deploy_role_subjects = [
    "${local.repo_claim}:ref:refs/heads/main",
  ]
  state_bucket_arn = "arn:aws:s3:::spikescore-tfstate-${data.aws_caller_identity.current.account_id}"
}

# Mesmo formato de trust para as duas roles; muda apenas a lista de subjects
# (a fronteira real: ci-read aceita PR, deploy só aceita a main).
data "aws_iam_policy_document" "github_oidc_trust" {
  for_each = {
    ci-read = local.ci_role_subjects
    deploy  = local.deploy_role_subjects
  }

  statement {
    effect  = "Allow"
    actions = ["sts:AssumeRoleWithWebIdentity"]

    principals {
      type        = "Federated"
      identifiers = [aws_iam_openid_connect_provider.github.arn]
    }

    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }

    condition {
      test     = "StringLike"
      variable = "token.actions.githubusercontent.com:sub"
      values   = each.value
    }
  }
}

# ---------- role de leitura: plan em PR ----------

resource "aws_iam_role" "ci_read" {
  name               = "${var.project_name}-ci-read"
  assume_role_policy = data.aws_iam_policy_document.github_oidc_trust["ci-read"].json
}

# Baseline de leitura mantida pela AWS: o refresh do `terraform plan` lê
# dezenas de serviços (Describe/Get/List) e uma policy manual vira
# whack-a-mole a cada recurso novo. ReadOnlyAccess NÃO inclui
# secretsmanager:GetSecretValue — valores de segredos ficam fora do plan.
resource "aws_iam_role_policy_attachment" "ci_read_readonly" {
  role       = aws_iam_role.ci_read.name
  policy_arn = "arn:aws:iam::aws:policy/ReadOnlyAccess"
}

# O refresh de aws_secretsmanager_secret_version chama GetSecretValue, que o
# ReadOnlyAccess exclui de propósito. Escopo: só os segredos do projeto — os
# mesmos valores já estão no state, que esta role lê via S3 de qualquer forma.
resource "aws_iam_role_policy" "ci_read_secrets" {
  name = "${var.project_name}-ci-read-secrets"
  role = aws_iam_role.ci_read.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = ["secretsmanager:GetSecretValue"]
      Resource = "arn:aws:secretsmanager:${var.aws_region}:${data.aws_caller_identity.current.account_id}:secret:${var.project_name}/*"
    }]
  })
}

# ---------- role de escrita: apply + deploys (somente main) ----------

resource "aws_iam_role" "deploy" {
  name               = "${var.project_name}-deploy"
  assume_role_policy = data.aws_iam_policy_document.github_oidc_trust["deploy"].json
}

# O apply também passa pela fase de refresh (as mesmas leituras do plan);
# a baseline ReadOnlyAccess cobre essas leituras account-level que não são
# endereçáveis por recurso (logs:DescribeLogGroups etc.)
resource "aws_iam_role_policy_attachment" "deploy_readonly" {
  role       = aws_iam_role.deploy.name
  policy_arn = "arn:aws:iam::aws:policy/ReadOnlyAccess"
}

# Passos de deploy do pipeline — todos escopados aos ARNs do projeto.
resource "aws_iam_role_policy" "deploy_app" {
  name = "${var.project_name}-deploy-app"
  role = aws_iam_role.deploy.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid      = "EstadoRemotoLeitura"
        Effect   = "Allow"
        Action   = ["s3:ListBucket"]
        Resource = local.state_bucket_arn
      },
      {
        Sid      = "EstadoRemotoObjetos"
        Effect   = "Allow"
        Action   = ["s3:GetObject"]
        Resource = "${local.state_bucket_arn}/*"
      },
      {
        Sid      = "EcrLogin"
        Effect   = "Allow"
        Action   = ["ecr:GetAuthorizationToken"]
        Resource = "*" # exigência da API: o token não é recurso endereçável
      },
      {
        Sid    = "EcrPush"
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability", "ecr:InitiateLayerUpload",
          "ecr:UploadLayerPart", "ecr:CompleteLayerUpload",
          "ecr:PutImage", "ecr:BatchGetImage", "ecr:DescribeImages",
        ]
        Resource = aws_ecr_repository.backend.arn
      },
      {
        Sid    = "EcsDeploy"
        Effect = "Allow"
        Action = [
          "ecs:DescribeServices", "ecs:DescribeTaskDefinition",
          "ecs:RegisterTaskDefinition", "ecs:DescribeTasks", "ecs:ListTasks",
        ]
        Resource = [
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:task-definition/${var.project_name}-backend:*",
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:service/${aws_ecs_cluster.main.name}/${var.project_name}-backend",
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:cluster/${aws_ecs_cluster.main.name}",
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:task/${aws_ecs_cluster.main.name}/*",
        ]
      },
      {
        Sid    = "CodeDeployDeploy"
        Effect = "Allow"
        Action = [
          "codedeploy:CreateDeployment", "codedeploy:GetDeployment",
          "codedeploy:GetDeploymentGroup", "codedeploy:GetDeploymentConfig",
          "codedeploy:RegisterApplicationRevision", "codedeploy:BatchGetDeployments",
          "codedeploy:BatchGetApplicationRevisions",
        ]
        Resource = [
          aws_codedeploy_app.backend.arn,
          aws_codedeploy_deployment_group.backend.arn,
          "arn:aws:codedeploy:${var.aws_region}:${data.aws_caller_identity.current.account_id}:deploymentconfig:CodeDeployDefault.ECSAllAtOnce",
        ]
      },
      {
        Sid      = "PassRoleDasTasks"
        Effect   = "Allow"
        Action   = ["iam:PassRole"]
        Resource = [aws_iam_role.task_execution.arn, aws_iam_role.task.arn]
        Condition = {
          StringEquals = { "iam:PassedToService" = "ecs-tasks.amazonaws.com" }
        }
      },
      {
        Sid    = "FrontendSync"
        Effect = "Allow"
        Action = ["s3:ListBucket", "s3:GetObject", "s3:PutObject", "s3:DeleteObject"]
        Resource = [
          aws_s3_bucket.frontend.arn,
          "${aws_s3_bucket.frontend.arn}/*",
        ]
      },
      {
        Sid      = "FrontendInvalidacao"
        Effect   = "Allow"
        Action   = ["cloudfront:CreateInvalidation", "cloudfront:GetInvalidation", "cloudfront:GetDistribution"]
        Resource = "arn:aws:cloudfront::${data.aws_caller_identity.current.account_id}:distribution/${aws_cloudfront_distribution.main.id}"
      }
    ]
  })
}

# O apply gerencia a stack inteira. Onde o serviço suporta resource-level,
# o escopo é o prefixo do projeto; onde a criação de recursos (VPC, ALB,
# CloudFront, RDS) não é endereçável na policy, Resource "*" é inevitável —
# a fronteira real dessa role é o trust (somente a main deste repositório).
resource "aws_iam_role_policy" "deploy_terraform_apply" {
  name = "${var.project_name}-deploy-terraform-apply"
  role = aws_iam_role.deploy.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid    = "EstadoRemotoEscrita"
        Effect = "Allow"
        Action = [
          "s3:ListBucket", "s3:GetObject", "s3:PutObject", "s3:DeleteObject",
        ]
        Resource = [local.state_bucket_arn, "${local.state_bucket_arn}/*"]
      },
      {
        Sid    = "RedeEComputeSemResourceLevel"
        Effect = "Allow"
        Action = [
          "ec2:*",
          "elasticloadbalancing:*",
          "rds:*",
          "cloudfront:*",
          "apigateway:*",
        ]
        Resource = "*" # create sem ARN endereçável (VPC, ALB, distribuição)
      },
      {
        Sid    = "RecursosDoProjeto"
        Effect = "Allow"
        Action = [
          "ecs:*",
          "ecr:*",
          "dynamodb:*",
          "lambda:*",
          "codedeploy:*",
        ]
        Resource = [
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:*/${var.project_name}*",
          "arn:aws:ecs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:*/${var.project_name}/*",
          aws_ecr_repository.backend.arn,
          aws_dynamodb_table.ws_connections.arn,
          "${aws_dynamodb_table.ws_connections.arn}/index/*",
          "arn:aws:lambda:${var.aws_region}:${data.aws_caller_identity.current.account_id}:function:${var.project_name}-*",
          "arn:aws:codedeploy:${var.aws_region}:${data.aws_caller_identity.current.account_id}:application:${var.project_name}-*",
          "arn:aws:codedeploy:${var.aws_region}:${data.aws_caller_identity.current.account_id}:deploymentgroup:${var.project_name}-*/*",
        ]
      },
      {
        Sid      = "SegredosDoProjeto"
        Effect   = "Allow"
        Action   = "secretsmanager:*"
        Resource = "arn:aws:secretsmanager:${var.aws_region}:${data.aws_caller_identity.current.account_id}:secret:${var.project_name}/*"
      },
      {
        Sid    = "LogsDoProjeto"
        Effect = "Allow"
        Action = "logs:*"
        Resource = [
          "arn:aws:logs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:log-group:/ecs/${var.project_name}-*",
          "arn:aws:logs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:log-group:/aws/lambda/${var.project_name}-*",
        ]
      },
      {
        Sid    = "IamDoProjeto"
        Effect = "Allow"
        Action = "iam:*"
        Resource = [
          "arn:aws:iam::${data.aws_caller_identity.current.account_id}:role/${var.project_name}-*",
          "arn:aws:iam::${data.aws_caller_identity.current.account_id}:policy/${var.project_name}-*",
          "arn:aws:iam::${data.aws_caller_identity.current.account_id}:oidc-provider/token.actions.githubusercontent.com",
        ]
      },
      {
        Sid    = "PassRoleInfra"
        Effect = "Allow"
        Action = ["iam:PassRole"]
        Resource = [
          aws_iam_role.task_execution.arn,
          aws_iam_role.task.arn,
          aws_iam_role.lambda_exec.arn,
          aws_iam_role.codedeploy.arn,
        ]
      },
      {
        Sid      = "AnexarPoliciesGerenciadas"
        Effect   = "Allow"
        Action   = ["iam:AttachRolePolicy", "iam:DetachRolePolicy"]
        Resource = "arn:aws:iam::${data.aws_caller_identity.current.account_id}:role/${var.project_name}-*"
      },
      {
        Sid    = "BucketsDoProjeto"
        Effect = "Allow"
        Action = "s3:*"
        Resource = [
          aws_s3_bucket.frontend.arn,
          "${aws_s3_bucket.frontend.arn}/*",
        ]
      }
    ]
  })
}

# comentário de teste do PR de validação do plan — removido ao fechar o PR
