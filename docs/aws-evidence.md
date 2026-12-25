# AWS deployment evidence (2026-12-25)

Captured from the live deployment before teardown. Used in report Section 7.6.
Screenshots: `report/screenshots/` (7-03 EC2, 7-04 security groups, 7-05 RDS, 7-08 Kafka UI).

## Resources (ap-south-1)
| Resource | Value |
|---|---|
| EC2 | `i-0e872e538030af9b2` (`ecom-docker-host`), t3.large, ap-south-1b, public IP 16.4.54.94, Amazon Linux 2023, IMDSv2 required |
| VPC / subnet | `vpc-001156bc866c2f0b7` (default) / `subnet-066c3a266f61cc923` |
| RDS | `ecom-mysql`, MySQL 8.4.13, db.t4g.micro, single-AZ (ap-south-1c), **PubliclyAccessible = False**, SG `sg-0481cb7532999a534` |
| Budget | `ecom-demo-6usd` — US $6/month, email alert at 80 % actual / 100 % forecast |

## Security group inbound rules (from `aws ec2 describe-security-groups`)
| SG | Port | Source |
|---|---|---|
| ecom-app-sg (`sg-01a43025757e5ce49`) | 8080/tcp | 0.0.0.0/0 |
| ecom-app-sg | 22/tcp | admin IP /32 only |
| ecom-db-sg (`sg-0481cb7532999a534`) | 3306/tcp | ecom-app-sg only (no CIDR) |

## `docker compose ps` on the EC2 host
```
NAME                        IMAGE                           SERVICE                STATUS                        PORTS
ecom-api-gateway            ecom/api-gateway                api-gateway            Up About a minute             0.0.0.0:8080->8080/tcp
ecom-kafka                  apache/kafka:3.9.1              kafka                  Up About a minute (healthy)   9092/tcp
ecom-kafka-ui               provectuslabs/kafka-ui:v0.7.2   kafka-ui               Up About a minute             127.0.0.1:8090->8080/tcp
ecom-notification-service   ecom/notification-service       notification-service   Up About a minute
ecom-order-service          ecom/order-service              order-service          Up About a minute
ecom-payment-service        ecom/payment-service            payment-service        Up About a minute
ecom-product-service        ecom/product-service            product-service        Up About a minute
ecom-redis                  redis:7.4-alpine                redis                  Up About a minute (healthy)   6379/tcp
ecom-user-service           ecom/user-service               user-service           Up About a minute
```
Only the gateway publishes a public port; Kafka UI is bound to localhost (reached via SSH tunnel).

## Smoke test from a laptop over the internet
```
$ bash scripts/smoke-test.sh http://16.4.54.94:8080
Smoke test against http://16.4.54.94:8080
  waiting for services
  ✔ register smoke-1798180396@example.com
  ✔ login (JWT issued)
  ✔ address 2
  ✔ search → product 6
  ✔ cart subtotal 421.06 INR
  ✔ checkout → order 2 PENDING_PAYMENT
  ✔ saga: order 2 → PAID via Kafka (1s)
  ✔ receipt pay_6d9302cfb3bb433a9a533a00
ALL CHECKS PASSED
```
(The same test run by `deploy.sh` on the host itself also passed: order 1 → PAID in 2 s.)

## Deployment notes / issues hit
- `provision.sh` from Git Bash on Windows: MSYS path conversion rewrote `/dev/xvda` → fixed with `MSYS_NO_PATHCONV=1`.
- Windows OpenSSH rejects a `.pem` readable by "Authenticated Users" → `icacls /inheritance:r` + `/remove:g`.
- First deploy on a fresh host: ~15 min (image builds); smoke test passed first time.
