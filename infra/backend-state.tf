terraform {
  # Estado remoto: bucket criado por infra/bootstrap (uma vez, state local lá).
  # use_lockfile = lock nativo do backend S3 (Terraform 1.10+) — substitui a
  # tabela DynamoDB de lock da decisão original; ver design.md da change
  # aws-deploy-infra.
  backend "s3" {
    bucket       = "spikescore-tfstate-184892497185"
    key          = "spikescore/terraform.tfstate"
    region       = "us-east-1"
    encrypt      = true
    use_lockfile = true
  }
}
