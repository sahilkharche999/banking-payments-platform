resource "aws_iam_role" "lambda_saga_dlq" {
  name = "${var.app_name}-${var.environment}-lambda-saga-dlq"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Action    = "sts:AssumeRole"
      Effect    = "Allow"
      Principal = { Service = "lambda.amazonaws.com" }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "lambda_basic" {
  role       = aws_iam_role.lambda_saga_dlq.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaBasicExecutionRole"
}

resource "aws_iam_role_policy" "lambda_sqs" {
  name = "sqs-dlq-access"
  role = aws_iam_role.lambda_saga_dlq.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect   = "Allow"
        Action   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes"]
        Resource = aws_sqs_queue.saga_dlq.arn
      },
      {
        Effect   = "Allow"
        Action   = ["cloudwatch:PutMetricData"]
        Resource = "*"
      }
    ]
  })
}

data "archive_file" "saga_dlq_handler" {
  type        = "zip"
  output_path = "${path.module}/lambda/saga_dlq_handler.zip"

  source {
    content  = <<-PYTHON
      import json, boto3, os

      cw = boto3.client('cloudwatch')

      def handler(event, context):
          for record in event.get('Records', []):
              body = json.loads(record['body'])
              transfer_id = body.get('transferId', 'unknown')
              print(f"DLQ: failed saga event transferId={transfer_id} body={body}")

              cw.put_metric_data(
                  Namespace='Payments/Saga',
                  MetricData=[{
                      'MetricName': 'SagaDLQMessage',
                      'Value': 1,
                      'Unit': 'Count',
                      'Dimensions': [
                          {'Name': 'Environment', 'Value': os.environ['ENVIRONMENT']}
                      ]
                  }]
              )
      PYTHON
    filename = "handler.py"
  }
}

resource "aws_lambda_function" "saga_dlq_alerter" {
  function_name    = "${var.app_name}-${var.environment}-saga-dlq-alerter"
  role             = aws_iam_role.lambda_saga_dlq.arn
  handler          = "handler.handler"
  runtime          = "python3.12"
  filename         = data.archive_file.saga_dlq_handler.output_path
  source_code_hash = data.archive_file.saga_dlq_handler.output_base64sha256
  timeout          = 30

  environment {
    variables = {
      ENVIRONMENT = var.environment
    }
  }

  depends_on = [aws_iam_role_policy_attachment.lambda_basic]
}

resource "aws_lambda_event_source_mapping" "saga_dlq" {
  event_source_arn = aws_sqs_queue.saga_dlq.arn
  function_name    = aws_lambda_function.saga_dlq_alerter.arn
  batch_size       = 10
}

resource "aws_cloudwatch_metric_alarm" "saga_dlq_depth" {
  alarm_name          = "${var.app_name}-${var.environment}-saga-dlq-depth"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 1
  metric_name         = "ApproximateNumberOfMessagesVisible"
  namespace           = "AWS/SQS"
  period              = 60
  statistic           = "Sum"
  threshold           = 0
  alarm_description   = "Saga DLQ has messages — transfers stuck in failed state"

  dimensions = {
    QueueName = aws_sqs_queue.saga_dlq.name
  }
}