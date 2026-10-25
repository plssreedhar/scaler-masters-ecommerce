#!/usr/bin/env bash
# Creates the four service databases and the app user on RDS. Idempotent. Run on the EC2 host from the repo root.
# Reads DB_HOST, MYSQL_USER, MYSQL_PASSWORD, RDS_MASTER_PASSWORD from .env
set -euo pipefail
set -a; source .env; set +a
: "${DB_HOST:?DB_HOST missing in .env}" "${RDS_MASTER_PASSWORD:?RDS_MASTER_PASSWORD missing in .env}"
sed -e "s/__APP_USER__/${MYSQL_USER:-ecom}/g" -e "s/__APP_PASSWORD__/${MYSQL_PASSWORD:?}/g" infra/aws/rds-init.sql \
  | docker run --rm -i mysql:8.4 mysql -h "$DB_HOST" -u admin -p"$RDS_MASTER_PASSWORD"
# (MySQL client via Docker: the distro's MariaDB client can't do MySQL 8.4's caching_sha2_password auth)
echo "RDS databases + user '${MYSQL_USER:-ecom}' ready on $DB_HOST"
