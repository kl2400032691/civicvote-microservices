#!/bin/bash
# Runs once, as root, the first time the server boots.
set -euxo pipefail
exec > >(tee /var/log/civicvote-setup.log) 2>&1

# 1. Extra memory so seven Java containers do not run out of RAM
fallocate -l 4G /swapfile
chmod 600 /swapfile
mkswap /swapfile
swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab

# 2. Install Git and Docker (the Docker script also installs the compose plugin)
apt-get update -y
apt-get install -y git curl
curl -fsSL https://get.docker.com | sh
systemctl enable --now docker

# 3. Download the project
cd /opt
git clone --branch ${repo_branch} ${repo_url} civicvote
cd civicvote

# 4. Write the secrets that docker-compose.yml reads
cat > .env <<'ENVEOF'
DB_PASSWORD=${db_password}
JWT_SECRET=${jwt_secret}
ADMIN_USERNAME=${admin_username}
ADMIN_PASSWORD=${admin_password}
VOTING_HASH_SECRET=${voting_hash_secret}
INTERNAL_API_KEY=${internal_api_key}
ENVEOF
chmod 600 .env

# 5. Build and start every microservice
docker compose up -d --build

echo "CivicVote setup finished"
