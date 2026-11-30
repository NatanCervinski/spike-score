output "state_bucket" {
  description = "Bucket do estado remoto — vai no bloco backend \"s3\" do módulo principal"
  value       = aws_s3_bucket.tfstate.bucket
}
