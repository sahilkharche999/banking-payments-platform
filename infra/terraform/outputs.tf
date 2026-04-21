output "alb_dns_name" {
  description = "ALB DNS — point your domain CNAME here"
  value       = aws_lb.main.dns_name
}

output "ecr_repository_url" {
  description = "ECR URL for docker push"
  value       = aws_ecr_repository.api.repository_url
}

output "ecs_cluster_name" {
  value = aws_ecs_cluster.main.name
}

output "ecs_service_name" {
  value = aws_ecs_service.api.name
}

output "rds_endpoint" {
  description = "RDS host:port"
  value       = aws_db_instance.postgres.endpoint
  sensitive   = true
}

output "redis_primary_endpoint" {
  value     = aws_elasticache_replication_group.redis.primary_endpoint_address
  sensitive = true
}

output "msk_bootstrap_brokers" {
  value     = aws_msk_cluster.main.bootstrap_brokers
  sensitive = true
}

output "saga_dlq_url" {
  value = aws_sqs_queue.saga_dlq.url
}