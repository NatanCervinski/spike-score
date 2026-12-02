# Outputs do canal em tempo real ficam em apigateway.tf.

output "alb_dns_name" {
  description = "DNS do ALB (origem da CloudFront; acesso direto é negado pelo header X-Origin-Verify)"
  value       = aws_lb.main.dns_name
}

output "ecr_repository_url" {
  description = "Repositório da imagem do backend (docker push)"
  value       = aws_ecr_repository.backend.repository_url
}

output "state_bucket" {
  description = "Bucket do estado remoto do Terraform"
  value       = "spikescore-tfstate-${data.aws_caller_identity.current.account_id}"
}

output "cloudfront_domain_name" {
  description = "URL pública do sistema (HTTPS) — frontend e /api/* na mesma origem"
  value       = aws_cloudfront_distribution.main.domain_name
}

output "frontend_bucket" {
  description = "Bucket do frontend (alvo do aws s3 sync no deploy manual)"
  value       = aws_s3_bucket.frontend.bucket
}

output "origin_verify_header" {
  description = "Valor do header X-Origin-Verify (para testes manuais do ALB)"
  value       = random_password.origin_verify.result
  sensitive   = true
}

output "cloudfront_distribution_id" {
  description = "ID da distribuição (para invalidação de cache no deploy do frontend)"
  value       = aws_cloudfront_distribution.main.id
}

output "ci_read_role_arn" {
  description = "Role OIDC de leitura (plan em PR) — configurar como variable do GitHub"
  value       = aws_iam_role.ci_read.arn
}

output "deploy_role_arn" {
  description = "Role OIDC de escrita (apply + deploys na main) — configurar como variable do GitHub"
  value       = aws_iam_role.deploy.arn
}
