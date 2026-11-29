output "public_ip" {
  description = "Fixed public IP of the server"
  value       = aws_eip.civicvote.public_ip
}

output "deployment_url" {
  description = "Base URL of the deployed API (through the Gateway)"
  value       = "http://${aws_eip.civicvote.public_ip}:8080"
}

output "login_endpoint" {
  description = "Try this in Postman (POST)"
  value       = "http://${aws_eip.civicvote.public_ip}:8080/api/auth/login"
}

output "eureka_dashboard" {
  description = "Service discovery dashboard (only reachable from admin_cidr)"
  value       = "http://${aws_eip.civicvote.public_ip}:8761"
}
