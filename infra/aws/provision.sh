#!/usr/bin/env bash
# Creates the AWS resources for the demo deployment with the AWS CLI v2 (alternative to clicking in the console).
#   Security groups (app + db) → RDS MySQL (private) → EC2 (Docker host) in the default VPC.
# Usage:  AWS_REGION=ap-south-1 KEY_NAME=my-keypair RDS_MASTER_PASSWORD='...' ./infra/aws/provision.sh
# Requires: aws CLI configured (aws configure), an existing EC2 key pair in the region.
set -euo pipefail
export MSYS_NO_PATHCONV=1   # Git Bash on Windows would otherwise rewrite /dev/xvda into a Windows path

REGION="${AWS_REGION:-ap-south-1}"
KEY_NAME="${KEY_NAME:?set KEY_NAME to an existing EC2 key pair name}"
RDS_MASTER_PASSWORD="${RDS_MASTER_PASSWORD:?set RDS_MASTER_PASSWORD (8+ chars, no / @ \" or spaces)}"
INSTANCE_TYPE="${INSTANCE_TYPE:-t3.large}"
DB_CLASS="${DB_CLASS:-db.t4g.micro}"
STATE="$(dirname "$0")/.state"
export AWS_DEFAULT_REGION="$REGION"

say() { printf '\n==> %s\n' "$*"; }

MY_IP="$(curl -fsS https://checkip.amazonaws.com | tr -d '\n')/32"
VPC_ID=$(aws ec2 describe-vpcs --filters Name=isDefault,Values=true --query 'Vpcs[0].VpcId' --output text)
say "Region $REGION, default VPC $VPC_ID, your IP $MY_IP"

say "Security group: ecom-app-sg (8080 from anywhere, 22 from your IP only)"
SG_APP=$(aws ec2 create-security-group --group-name ecom-app-sg --vpc-id "$VPC_ID" \
  --description "ecom EC2 host: gateway 8080 public, SSH from admin IP" --query GroupId --output text)
aws ec2 authorize-security-group-ingress --group-id "$SG_APP" --protocol tcp --port 8080 --cidr 0.0.0.0/0 >/dev/null
aws ec2 authorize-security-group-ingress --group-id "$SG_APP" --protocol tcp --port 22 --cidr "$MY_IP" >/dev/null

say "Security group: ecom-db-sg (3306 only from ecom-app-sg)"
SG_DB=$(aws ec2 create-security-group --group-name ecom-db-sg --vpc-id "$VPC_ID" \
  --description "ecom RDS: MySQL only from the app security group" --query GroupId --output text)
aws ec2 authorize-security-group-ingress --group-id "$SG_DB" --protocol tcp --port 3306 --source-group "$SG_APP" >/dev/null

say "RDS MySQL 8.4 ($DB_CLASS, 20 GB gp3, not publicly accessible) — takes ~5-10 min"
aws rds create-db-instance --db-instance-identifier ecom-mysql \
  --engine mysql --engine-version 8.4 --db-instance-class "$DB_CLASS" \
  --master-username admin --master-user-password "$RDS_MASTER_PASSWORD" \
  --allocated-storage 20 --storage-type gp3 \
  --vpc-security-group-ids "$SG_DB" --no-publicly-accessible --no-multi-az \
  --backup-retention-period 1 --tags Key=project,Value=ecom >/dev/null

say "EC2 $INSTANCE_TYPE, Amazon Linux 2023, 30 GB gp3, bootstrap via user-data"
INSTANCE_ID=$(aws ec2 run-instances \
  --image-id resolve:ssm:/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64 \
  --instance-type "$INSTANCE_TYPE" --key-name "$KEY_NAME" --security-group-ids "$SG_APP" \
  --user-data "file://$(dirname "$0")/ec2-user-data.sh" \
  --block-device-mappings 'DeviceName=/dev/xvda,Ebs={VolumeSize=30,VolumeType=gp3}' \
  --tag-specifications 'ResourceType=instance,Tags=[{Key=Name,Value=ecom-docker-host},{Key=project,Value=ecom}]' \
  --query 'Instances[0].InstanceId' --output text)

cat > "$STATE" <<STATE_EOF
REGION=$REGION
SG_APP=$SG_APP
SG_DB=$SG_DB
INSTANCE_ID=$INSTANCE_ID
STATE_EOF

say "Waiting for EC2 to run…"
aws ec2 wait instance-running --instance-ids "$INSTANCE_ID"
PUBLIC_IP=$(aws ec2 describe-instances --instance-ids "$INSTANCE_ID" \
  --query 'Reservations[0].Instances[0].PublicIpAddress' --output text)
echo "PUBLIC_IP=$PUBLIC_IP" >> "$STATE"

say "Waiting for RDS to become available…"
aws rds wait db-instance-available --db-instance-identifier ecom-mysql
DB_HOST=$(aws rds describe-db-instances --db-instance-identifier ecom-mysql \
  --query 'DBInstances[0].Endpoint.Address' --output text)
echo "DB_HOST=$DB_HOST" >> "$STATE"

say "Done."
cat <<NEXT
  EC2 public IP : $PUBLIC_IP
  RDS endpoint  : $DB_HOST
  Next (see docs/deployment.md, step 3):
    ssh -i <your-key>.pem ec2-user@$PUBLIC_IP
    git clone <your repo> ecom && cd ecom
    cp .env.example .env   # set DB_HOST=$DB_HOST, MYSQL_PASSWORD, JWT_SECRET, RDS_MASTER_PASSWORD
    ./infra/aws/deploy.sh
  Ids saved in $STATE (used by teardown.sh).
NEXT
