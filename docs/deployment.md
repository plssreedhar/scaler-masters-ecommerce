# Deployment (report Chapter 7)

Two targets from the same images:
1. **Local / demo:** everything in Docker Compose on one machine.
2. **AWS:** one EC2 Docker host running the 6 services + Redis + Kafka, with **Amazon RDS for MySQL** as the managed database,
   inside a VPC with least-privilege security groups.

## 1. Containerisation
- **One multi-stage `Dockerfile`** for all services (`--build-arg SERVICE=…`): stage 1 builds only that Maven module
  (BuildKit cache mount shares the Maven repo across builds); stage 2 is `eclipse-temurin:21-jre`, runs as a **non-root**
  user, heap sized from the container limit (`-XX:MaxRAMPercentage=70`).
- **`docker-compose.yml`**: infrastructure (MySQL, Redis, Kafka, Kafka UI) always; the six services under the `app` profile.
  Services reach each other by container name on the compose network; **only the gateway publishes a port (8080)**.
- **`docker-compose.aws.yml`** overlay: disables local MySQL (RDS instead), un-publishes Redis/Kafka, binds Kafka UI to
  localhost (SSH tunnel only).

```bash
# local, full stack
docker compose --profile app up -d --build
bash scripts/smoke-test.sh            # register → login → address → cart → checkout → PAID → receipt
```

## 2. AWS architecture
```mermaid
flowchart TB
    user((Customer / Examiner)) -- "HTTP :8080" --> igw[Internet Gateway]
    subgraph aws["AWS Region ap-south-1 (Mumbai)"]
      subgraph vpc["VPC (default) — public subnet"]
        igw --> ec2
        subgraph ec2["EC2 t3.large · Amazon Linux 2023 · SG ecom-app-sg (in: 8080 any, 22 admin IP)"]
          gw[api-gateway :8080]
          us[user-service]
          ps[product-service]
          os[order-service]
          pay[payment-service]
          ns[notification-service]
          redis[(Redis cache + carts)]
          kafka{{Kafka KRaft}}
          gw --> us & ps & os & pay
          ps --- redis
          os --- redis
          us & os & pay & ns --- kafka
        end
        subgraph rds["RDS MySQL 8.4 · db.t4g.micro · not public · SG ecom-db-sg (in: 3306 from ecom-app-sg only)"]
          db[(user_db · product_db · order_db · payment_db)]
        end
        us & ps & os & pay -- "3306" --> db
      end
    end
```

### Security groups (least privilege)
| SG | Inbound | Source | Why |
|---|---|---|---|
| `ecom-app-sg` (EC2) | TCP 8080 | 0.0.0.0/0 | public API via the gateway only |
| `ecom-app-sg` (EC2) | TCP 22 | your IP /32 | admin SSH |
| `ecom-db-sg` (RDS) | TCP 3306 | `ecom-app-sg` | only the app host can reach MySQL |
Services 8081–8085, Redis 6379, Kafka 9092 are **not** exposed — they live on the Docker network inside the host.

### Why this shape (cost vs. production)
| Choice | Demo (this project) | Production upgrade |
|---|---|---|
| Compute | 1 EC2 + Docker Compose | ECS Fargate / EKS, one service per task, ALB in front, Auto Scaling |
| Database | RDS MySQL single-AZ, db.t4g.micro | Multi-AZ, larger class, read replica for catalog reads |
| Cache | Redis container | Amazon ElastiCache for Redis |
| Messaging | Kafka container (1 broker) | Amazon MSK (3 brokers, replication factor 3) |
| Email | log sender | Amazon SES |
| TLS / domain | none (HTTP :8080) | ALB + ACM certificate + Route 53 |
| Secrets | `.env` on host | AWS Secrets Manager / SSM Parameter Store |
Elastic Beanstalk was considered; a single EC2 + Compose was chosen because it runs the exact same compose file as local
development (identical environments), and Kafka/Redis would otherwise need MSK/ElastiCache (higher cost for a demo).

Approximate cost while running (ap-south-1, on-demand, verify with the AWS Pricing Calculator): EC2 t3.large ≈ $0.09/h,
RDS db.t4g.micro ≈ $0.02/h, plus small EBS/IPv4 charges → **roughly $3/day. Run `teardown.sh` after taking screenshots.**

## 3. Step by step

### A. Provision (≈ 15 min; CLI script or console)
Prereqs: AWS account, `aws configure` done, an EC2 key pair in ap-south-1 (EC2 → Key pairs → Create, download `.pem`).
```bash
AWS_REGION=ap-south-1 KEY_NAME=<your-key> RDS_MASTER_PASSWORD='<strong-pass>' bash infra/aws/provision.sh
```
Creates the two security groups, RDS (private) and the EC2 host (bootstraps Docker, Compose, Buildx, swap via
`infra/aws/ec2-user-data.sh`), then prints the EC2 IP and RDS endpoint. *(Console alternative: create the same resources
by hand using the table above; paste `ec2-user-data.sh` into "Advanced details → User data".)*

### B. Deploy on the EC2 host (≈ 15 min, first build is the slow part)
```bash
ssh -i <your-key>.pem ec2-user@<EC2_PUBLIC_IP>
ls ~/BOOTSTRAP_DONE                         # wait until it exists (~2 min after launch)
gh auth login   # or: git clone https://<user>:<github-PAT>@github.com/plssreedhar/scaler-masters-ecommerce.git
git clone https://github.com/plssreedhar/scaler-masters-ecommerce.git ecom && cd ecom
cp .env.example .env && nano .env           # fill the AWS section: DB_HOST, RDS_MASTER_PASSWORD, MYSQL_PASSWORD, JWT_SECRET
bash infra/aws/deploy.sh                    # init RDS DBs → build 6 images → up → wait → smoke test
```
(`gh` isn't preinstalled on Amazon Linux; the PAT URL form is simplest for a private repo — use a fine-grained,
read-only token and delete it afterwards.)

### C. Verify from your laptop
```bash
bash scripts/smoke-test.sh http://<EC2_PUBLIC_IP>:8080
```
Kafka UI: `ssh -i <key>.pem -L 8090:localhost:8090 ec2-user@<IP>` → http://localhost:8090

### D. Tear down
```bash
bash infra/aws/teardown.sh
```

## 4. Screenshot checklist for the report
- [ ] EC2 → Instances: `ecom-docker-host` running (type, AZ, public IP)
- [ ] EC2 → Security Groups: inbound rules of `ecom-app-sg` and `ecom-db-sg`
- [ ] RDS → Databases: `ecom-mysql` (engine 8.4, class, **Publicly accessible: No**, VPC/SG)
- [ ] VPC → Your VPCs / Subnets (the VPC and subnet the instance + RDS are in)
- [ ] Terminal: `docker compose ps` on EC2 (all containers Up)
- [ ] Terminal: `smoke-test.sh` against the public IP — ALL CHECKS PASSED
- [ ] Browser: `http://<IP>:8080/actuator/gateway/routes` (or a product search) from the internet
- [ ] Kafka UI (tunnel): topics with messages (order.created, payment.completed)
- [ ] `docker logs ecom-notification-service` showing an "EMAIL" block
- [ ] (optional) CloudWatch EC2 CPU graph during a short k6 run against the public IP
