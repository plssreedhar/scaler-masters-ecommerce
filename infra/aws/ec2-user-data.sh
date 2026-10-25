#!/bin/bash
# EC2 bootstrap (Amazon Linux 2023): Docker + Compose + Buildx, git, jq, 2 GB swap. Runs once at first boot.
set -euxo pipefail

dnf -y update
dnf -y install docker git jq
systemctl enable --now docker
usermod -aG docker ec2-user

PLUGINS=/usr/local/lib/docker/cli-plugins
mkdir -p "$PLUGINS"
curl -fsSL "https://github.com/docker/compose/releases/download/v2.29.7/docker-compose-linux-x86_64" -o "$PLUGINS/docker-compose"
curl -fsSL "https://github.com/docker/buildx/releases/download/v0.17.1/buildx-v0.17.1.linux-amd64" -o "$PLUGINS/docker-buildx"
chmod +x "$PLUGINS/docker-compose" "$PLUGINS/docker-buildx"

# Swap protects against OOM during the six Maven builds.
if [ ! -f /swapfile ]; then
  dd if=/dev/zero of=/swapfile bs=1M count=2048
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo "bootstrap complete" > /home/ec2-user/BOOTSTRAP_DONE
