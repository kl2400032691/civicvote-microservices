variable "aws_region" {
  description = "AWS region to deploy in"
  type        = string
  default     = "ap-south-1" # Mumbai
}

variable "project_name" {
  description = "Name used to tag and name resources"
  type        = string
  default     = "civicvote"
}

variable "instance_type" {
  description = "Server size. 7 Java containers need at least 4 GB RAM."
  type        = string
  default     = "t3.medium"
}

variable "key_name" {
  description = "Optional: name of an existing EC2 key pair for SSH. Leave null to skip."
  type        = string
  default     = null
}

variable "admin_cidr" {
  description = "Your public IP in CIDR form, e.g. 203.0.113.25/32. Only this IP can open Eureka and SSH."
  type        = string
}

variable "repo_url" {
  description = "Public GitHub repository that contains docker-compose.yml"
  type        = string
  default     = "https://github.com/kl2400032691/civicvote-microservices.git"
}

variable "repo_branch" {
  description = "Branch to deploy"
  type        = string
  default     = "main"
}

variable "admin_username" {
  description = "Username of the seeded CivicVote admin"
  type        = string
  default     = "admin1"
}

variable "admin_password" {
  description = "Password of the seeded CivicVote admin (letters and numbers only)"
  type        = string
  sensitive   = true
}
