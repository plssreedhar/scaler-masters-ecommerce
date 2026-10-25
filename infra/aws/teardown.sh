#!/usr/bin/env bash
# Deletes everything provision.sh created (stops all charges). RDS is deleted WITHOUT a final snapshot.
set -euo pipefail
STATE="$(dirname "$0")/.state"
[ -f "$STATE" ] || { echo "No $STATE — nothing to tear down"; exit 1; }
# shellcheck disable=SC1090
source "$STATE"
export AWS_DEFAULT_REGION="$REGION"

read -r -p "Delete EC2 $INSTANCE_ID, RDS ecom-mysql and security groups in $REGION? Type 'yes': " ok
[ "$ok" = "yes" ] || exit 1

aws ec2 terminate-instances --instance-ids "$INSTANCE_ID" >/dev/null
aws rds delete-db-instance --db-instance-identifier ecom-mysql --skip-final-snapshot --delete-automated-backups >/dev/null
echo "Waiting for EC2 termination and RDS deletion (~5-10 min)…"
aws ec2 wait instance-terminated --instance-ids "$INSTANCE_ID"
aws rds wait db-instance-deleted --db-instance-identifier ecom-mysql
aws ec2 delete-security-group --group-id "$SG_DB"
aws ec2 delete-security-group --group-id "$SG_APP"
mv "$STATE" "$STATE.deleted"
echo "All resources deleted."
