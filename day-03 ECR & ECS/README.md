# SimpleLMS — Java Web App to AWS ECS with Docker, ECR, and GitHub Actions

A hands-on, end-to-end DevOps practice project demonstrating how to build a **Java Servlet/JSP web application (SimpleLMS)** with **Maven**, run it on **Apache Tomcat**, containerize it with **Docker**, store images in **Amazon ECR**, deploy on **Amazon ECS (Fargate)**, and automate releases with **GitHub Actions CI/CD**.

---

## Architecture Overview

```mermaid
flowchart LR
    Dev["Developer (git push)"] --> GH["GitHub Repo (DockerPractice)"]
    GH --> GA["GitHub Actions Runner"]
    GA --> MVN["Maven Build & Test (target/lms-webapp.war)"]
    MVN --> D["Docker Build (Tomcat 10.1 + ROOT.war)"]
    D --> ECR["Amazon ECR (lms-webapp)"]
    ECR --> ECS["Amazon ECS Fargate (lms-cluster / lms-service)"]
    User["Browser (:8080)"] --> ECS
```

**Flow summary:**
1. **Local Development:** Build with Maven → deploy `ROOT.war` to Apache Tomcat.
2. **Manual Cloud Deployment:** Clone repo on EC2 → build WAR → build Docker image → push to ECR → run on ECS Fargate.
3. **Automated CI/CD:** Pushing to `main` triggers GitHub Actions to run tests, build the Docker image, push to ECR, and deploy a new ECS task revision automatically.

---


## Step-by-Step Implementation Guide


### Step 3: Set Up AWS IAM Permissions & EC2 Instance

#### IAM User Policies (console & CLI user)
Instead of using the AWS root account, attach these policies to an **IAM user**:
- `AmazonEC2FullAccess`
- `AmazonEC2ContainerRegistryFullAccess`
- `AmazonECS_FullAccess`
- Inline policy **`AllowPassEcsTaskExecutionRole`** (allows ECS to assume `ecsTaskExecutionRole`):
  ```json
  {
    "Version": "2012-10-17",
    "Statement": [
      {
        "Effect": "Allow",
        "Action": "iam:PassRole",
        "Resource": "arn:aws:iam::<YOUR-ACCOUNT-ID>:role/ecsTaskExecutionRole",
        "Condition": {
          "StringEquals": {
            "iam:PassedToService": "ecs-tasks.amazonaws.com"
          }
        }
      }
    ]
  }
  ```

#### Launch EC2 Instance
- **AMI:** Ubuntu or Amazon Linux 2023 (64-bit x86 — builds `linux/amd64` images natively for ECS)
- **Type:** `t2.micro` or `t3.micro` (cost-conscious practice instance)
- **Security Group inbound rules:**
  - SSH (`22`) → My IP
  - Custom TCP (`8080`) → My IP

#### Install Tools on EC2
- **Ubuntu:**
  ```bash
  sudo apt update
  sudo apt install -y git docker.io openjdk-17-jdk maven
  sudo systemctl enable --now docker
  sudo usermod -aG docker ubuntu
  newgrp docker
  ```
- **Amazon Linux 2023:**
  ```bash
  sudo dnf update -y
  sudo dnf install -y git docker java-17-amazon-corretto-devel maven
  sudo systemctl enable --now docker
  sudo usermod -aG docker ec2-user
  newgrp docker
  ```

#### Clone the Repo & Build the WAR on EC2
```bash
git clone https://github.com/muskuVenkatesh/DockerPractice.git
cd "DockerPractice/day-03 ECR & ECS"
mvn clean package
```

---

### Step 4: Containerize with Docker on EC2

#### `Dockerfile`
```dockerfile
FROM tomcat:10.1-jdk17

# Remove Tomcat's default apps so our LMS replaces the welcome page
RUN rm -rf /usr/local/tomcat/webapps/*

# Copy the Maven-built WAR as ROOT.war so the app opens at "/"
COPY target/lms-webapp.war /usr/local/tomcat/webapps/ROOT.war

# Document the port Tomcat listens on inside the container
EXPOSE 8080

# Start Tomcat in the foreground so the container stays alive
CMD ["catalina.sh", "run"]
```

#### Build, Tag, and Run
```bash
docker build -t lms-webapp:1.0.0 .
docker images lms-webapp

docker run --rm -d --name my-lms -p 8080:8080 lms-webapp:1.0.0
docker ps
```

Open in browser: `http://<EC2-PUBLIC-IP>:8080/`

---

### Step 5: Push the Docker Image to Amazon ECR

1. **Create a private ECR repository** (Region: `ap-south-2`):
   - **Repository name:** `lms-webapp`
   - **URI:** `<ACCOUNT_ID>.dkr.ecr.ap-south-2.amazonaws.com/lms-webapp`

2. **Attach an IAM Role to EC2 (avoid storing access keys on EC2):**
   - IAM → Roles → Create role → Trusted entity: **EC2**
   - Attach policy: `AmazonEC2ContainerRegistryPowerUser`
   - Name: `ec2-ecr-push-role`
   - EC2 → Instance → Actions → Security → Modify IAM role → select `ec2-ecr-push-role`

3. **Authenticate, tag, push, and verify from EC2:**
   ```bash
   AWS_REGION=ap-south-2
   ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
   ECR_URI="${ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com/lms-webapp"

   # Log in to ECR (token valid for 12 hours)
   aws ecr get-login-password --region "$AWS_REGION" \
     | docker login --username AWS --password-stdin "${ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com"

   # Tag local image with the ECR URI
   docker tag lms-webapp:1.0.0 "${ECR_URI}:1.0.0"

   # Push to ECR
   docker push "${ECR_URI}:1.0.0"

   # Verify image tag is stored in ECR
   aws ecr describe-images --repository-name lms-webapp --region "$AWS_REGION"
   ```

---

### Step 6: Deploy to Amazon ECS (Fargate)

#### Key ECS Concepts
- **Cluster (`lms-cluster`):** Logical group for your services; Fargate provides serverless compute.
- **Task Definition (`lms-task`):** Blueprint specifying image URI, CPU/memory, port mappings, logs, and execution role.
- **Service (`lms-service`):** Keeps the desired number of tasks running and replaces failed containers automatically.

#### Configuration Used
1. **Cluster:** `lms-cluster` (Infrastructure: **AWS Fargate**)
2. **Task Definition:**
   - Family: `lms-task`
   - Launch type: `AWS Fargate`
   - OS / Architecture: `Linux/X86_64`
   - CPU / Memory: `0.5 vCPU` / `1 GB`
   - Task execution role: `ecsTaskExecutionRole` (lets ECS pull from ECR and write CloudWatch Logs)
   - Container name: `lms-container`
   - Image URI: `<ACCOUNT_ID>.dkr.ecr.ap-south-2.amazonaws.com/lms-webapp:1.0.0`
   - Container port: `8080` (TCP / HTTP)
3. **Service:**
   - Service name: `lms-service`
   - Desired tasks: `1`
   - VPC: Default VPC (public subnets)
   - Security Group: `lms-ecs-sg` (Inbound: Custom TCP `8080` from My IP)
   - Public IP: **Enabled** *(required to pull from ECR and receive browser traffic without a NAT Gateway or Load Balancer)*
   - Load Balancer: **None** *(skipped for cost-conscious learning; add an ALB in production for a stable DNS name, HTTPS, and zero-downtime routing)*

#### Verify Deployment
1. Wait until `lms-service` shows **1/1 tasks running**.
2. Open the running task → copy its **Public IP**.
3. Visit `http://<TASK-PUBLIC-IP>:8080/`.

---

### Step 7: Automate Deployment with GitHub Actions (CI/CD)

#### 1. Add GitHub Secrets
In GitHub → **Repository Settings → Secrets and variables → Actions**, add:
- `AWS_ACCESS_KEY_ID`
- `AWS_SECRET_ACCESS_KEY`

*(In production, prefer passwordless **AWS OIDC** instead of long-lived access keys.)*

#### 2. Place Workflow File at Repo Root
GitHub Actions **only** detects workflows inside `<REPO-ROOT>/.github/workflows/`.
Create **`DockerPractice/.github/workflows/deploy.yml`**:

- **Triggers:** Push to `main` (only when files under `day-03 ECR & ECS/**` or `.github/workflows/deploy.yml` change) + manual `workflow_dispatch`.
- **Pipeline steps:**
  1. Check out source code (`actions/checkout@v4`).
  2. Install JDK 17 with Maven cache (`actions/setup-java@v4`).
  3. Build and test WAR with `mvn -B clean package` inside `day-03 ECR & ECS`.
  4. Configure AWS credentials (`aws-actions/configure-aws-credentials@v4`).
  5. Log in to Amazon ECR (`aws-actions/amazon-ecr-login@v2`).
  6. Build Docker image inside `day-03 ECR & ECS`, tag with `${{ github.sha }}`, and push to ECR.
  7. Download the current `lms-task` definition and strip read-only fields with `jq`.
  8. Replace the container image URI (`aws-actions/amazon-ecs-render-task-definition@v1`).
  9. Deploy the new revision to `lms-service` and wait for stability (`aws-actions/amazon-ecs-deploy-task-definition@v2`).

#### 3. Push to Trigger
```bash
git add .github/workflows/deploy.yml "day-03 ECR & ECS"
git commit -m "Add GitHub Actions CI/CD workflow for ECS"
git push origin main
```

Watch the run in GitHub → **Actions**, then verify the new task revision in **ECS → `lms-cluster` → `lms-service`**.

---




