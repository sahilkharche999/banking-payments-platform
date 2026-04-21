resource "aws_security_group" "msk" {
  name_prefix = "${var.app_name}-msk-"
  vpc_id      = module.vpc.vpc_id

  ingress {
    from_port       = 9092
    to_port         = 9092
    protocol        = "tcp"
    security_groups = [aws_security_group.ecs_tasks.id]
  }

  ingress {
    from_port       = 9094
    to_port         = 9094
    protocol        = "tcp"
    security_groups = [aws_security_group.ecs_tasks.id]
  }
}

resource "aws_msk_configuration" "main" {
  name              = "${var.app_name}-${var.environment}"
  kafka_versions    = ["3.6.0"]

  server_properties = <<-PROPS
    auto.create.topics.enable=false
    default.replication.factor=3
    min.insync.replicas=2
    num.partitions=3
    log.retention.hours=168
    log.segment.bytes=1073741824
    PROPS
}

resource "aws_msk_cluster" "main" {
  cluster_name           = "${var.app_name}-${var.environment}"
  kafka_version          = "3.6.0"
  number_of_broker_nodes = var.environment == "prod" ? 3 : 1

  broker_node_group_info {
    instance_type   = "kafka.t3.small"
    client_subnets  = slice(module.vpc.private_subnets, 0, var.environment == "prod" ? 3 : 1)
    storage_info {
      ebs_storage_info {
        volume_size = 100
      }
    }
    security_groups = [aws_security_group.msk.id]
  }

  configuration_info {
    arn      = aws_msk_configuration.main.arn
    revision = aws_msk_configuration.main.latest_revision
  }

  encryption_info {
    encryption_in_transit {
      client_broker = "TLS_PLAINTEXT"
      in_cluster    = true
    }
  }

  tags = {
    Name = "${var.app_name}-${var.environment}-kafka"
  }
}

# SQS DLQ for Saga events that exhaust all Kafka retries
resource "aws_sqs_queue" "saga_dlq" {
  name                      = "${var.app_name}-${var.environment}-saga-dlq"
  message_retention_seconds = 1209600 # 14 days
  kms_master_key_id         = "alias/aws/sqs"
}

resource "aws_sqs_queue" "saga_retry" {
  name                       = "${var.app_name}-${var.environment}-saga-retry"
  visibility_timeout_seconds = 300
  message_retention_seconds  = 86400

  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.saga_dlq.arn
    maxReceiveCount     = 3
  })
}
