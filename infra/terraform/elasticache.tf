resource "aws_security_group" "redis" {
  name_prefix = "${var.app_name}-redis-"
  vpc_id      = module.vpc.vpc_id

  ingress {
    from_port       = 6379
    to_port         = 6379
    protocol        = "tcp"
    security_groups = [aws_security_group.ecs_tasks.id]
  }
}

resource "aws_elasticache_subnet_group" "main" {
  name       = "${var.app_name}-${var.environment}"
  subnet_ids = module.vpc.private_subnets
}

resource "aws_elasticache_replication_group" "redis" {
  replication_group_id = "${var.app_name}-${var.environment}"
  description          = "Redis for idempotency keys and rate limiting"

  node_type               = "cache.t3.micro"
  num_cache_clusters      = var.environment == "prod" ? 2 : 1
  automatic_failover_enabled = var.environment == "prod"

  engine_version          = "7.1"
  port                    = 6379
  parameter_group_name    = "default.redis7"

  subnet_group_name       = aws_elasticache_subnet_group.main.name
  security_group_ids      = [aws_security_group.redis.id]

  at_rest_encryption_enabled = true
  transit_encryption_enabled = true

  tags = {
    Name = "${var.app_name}-${var.environment}-redis"
  }
}