# Infoveri Deployment Guide

## 1. Architecture Overview

```text
                        HTTPS (443)
                             |
                   +--------------------+
                   |   AWS ALB Ingress  |  (ACM TLS, HTTP -> HTTPS redirect)
                   +--------------------+
                      /              \
            path: /api                path: /
                    /                  \
      +---------------------+    +----------------------+
      |  infoveri-backend   |    |  infoveri-frontend   |
      |  Spring Boot 4 (21) |    |  Nginx Unprivileged  |
      |  ClusterIP :80->8080|    |  ClusterIP :80->8080 |
      +---------------------+    +----------------------+
          |             |
    Postgres (5432/6543)  HTTPS (443)
          |             |
      +---------------------+
      |      Supabase       |
      |  DB + Storage Bucket|
      +---------------------+
```

- **Same-origin routing** via ALB Ingress (`/api` -> backend, `/` -> frontend) eliminates CORS issues in production.
- **Database & Storage** are hosted on Supabase; no database runs inside Kubernetes.

---

## 2. Prerequisites

### Local / Operator Machine
- **JDK 21**, **Node.js LTS**, **Docker** (with Compose v2)
- **AWS CLI v2**, **kubectl** (with Kustomize), optional **kustomize** CLI

### Jenkins Server (Amazon Linux 2 EC2)
- **JDK 21** (configured in Jenkins as tool `JDK21`)
- **Docker** (Jenkins user in `docker` group; never `chmod 777 /var/run/docker.sock`)
- **kubectl** and **AWS CLI v2**
- **Trivy** (`trivy` binary on `PATH`)
- **SonarQube** container on port `9000` + Jenkins `SonarQube` server config
- **Jenkins Plugins**: GitLab / Generic Webhook Trigger, SonarQube Scanner, Pipeline Utility Steps, Slack Notification, AWS Credentials

### Scoped IAM & Kubernetes RBAC (Least Privilege)
- **AWS IAM** for Jenkins deploy role/credentials (`aws-eks-deploy-creds`): `eks:DescribeCluster` on `EKS-1` (no `AdministratorAccess`).
- **Kubernetes RBAC**: `Role` + `RoleBinding` in namespace `webapps` granting `get, list, watch, create, update, patch` on `deployments`, `services`, `configmaps`, `ingresses`, `horizontalpodautoscalers`, `poddisruptionbudgets`, `networkpolicies`, and `pods/exec` (for smoke test).

---

## 3. One-Time Cluster Setup (AWS EKS)

Target cluster: **`EKS-1`** in **`us-east-1`**, managed node group of `t3.medium` nodes (2–4 nodes), namespace **`webapps`**.

1. **Configure kubeconfig:**
   ```bash
   aws eks update-kubeconfig --region us-east-1 --name EKS-1
   ```
2. **Create namespace:**
   ```bash
   kubectl create namespace webapps --dry-run=client -o yaml | kubectl apply -f -
   ```
3. **Create Kubernetes Secret (`infoveri-secrets`):**
   Never commit real secrets. Create `infoveri-secrets` directly from environment variables:
   ```bash
   kubectl -n webapps create secret generic infoveri-secrets \
     --from-literal=DB_URL="$DB_URL" \
     --from-literal=DB_USERNAME="$DB_USERNAME" \
     --from-literal=DB_PASSWORD="$DB_PASSWORD" \
     --from-literal=SUPABASE_SECRET_KEY="$SUPABASE_SECRET_KEY" \
     --from-literal=JWT_SECRET="$JWT_SECRET" \
     --from-literal=SMTP_HOST="$SMTP_HOST" \
     --from-literal=SMTP_PORT="${SMTP_PORT:-587}" \
     --from-literal=SMTP_USERNAME="$SMTP_USERNAME" \
     --from-literal=SMTP_PASSWORD="$SMTP_PASSWORD" \
     --from-literal=ADMIN_EMAIL="$ADMIN_EMAIL" \
     --from-literal=ADMIN_PASSWORD="$ADMIN_PASSWORD"
   ```
4. **Install AWS Load Balancer Controller** (if not already installed in `kube-system`) and request an **ACM TLS certificate** in `us-east-1` for your domain.
5. **Update placeholders** in `k8s/base/configmap.yaml`, `k8s/base/ingress.yaml`, `k8s/overlays/prod/kustomization.yaml`, and `dms-backend/Jenkinsfile` (see Section 10).

---

## 4. First Deployment

1. Validate rendered manifests:
   ```bash
   kubectl kustomize k8s/overlays/prod
   kubectl apply --dry-run=client -k k8s/overlays/prod
   ```
2. Deploy frontend manually first (or together with backend):
   ```bash
   REGISTRY=<your-dockerhub-user> TAG=0.0.1 ./scripts/deploy-frontend.sh
   ```
3. Trigger the `dms-backend` Jenkins pipeline on `main` (or apply `kubectl apply -k k8s/overlays/prod` after pushing the backend image).

---

## 5. Normal Deployment

### Backend (Automated via Jenkins)
- **Job Type**: Pipeline from SCM (or Multibranch Pipeline)
- **Repository**: Infoveri GitLab repo
- **Script Path**: `dms-backend/Jenkinsfile`
- **Trigger**: GitLab webhook. Stages are guarded by `changeset 'dms-backend/**'`, so frontend-only commits skip cleanly.
- **Flow**: Checkout -> Maven `clean verify` (JDK 21 + JUnit) -> SonarQube + Quality Gate -> Docker build -> Trivy scan (`HIGH,CRITICAL`) -> Docker Hub push (`main` only) -> EKS Kustomize deploy (`main` only, auto-rollback on failure) -> Readiness smoke test -> Slack notification.

### Frontend (Manual Script)
```bash
REGISTRY=<your-dockerhub-user> TAG=<version> ./scripts/deploy-frontend.sh
```

### Adding the Frontend to CI Later
1. Create a frontend pipeline using the optional [frontend stage snippet](jenkins/FRONTEND_PIPELINE_SNIPPET.groovy) and the existing backend pipeline as a model.
2. Replace Maven stages with `dir('frontend') { sh 'npm ci && npm run build && npm test' }`.
3. Keep `changeset 'frontend/**'`, Trivy scan, Docker Hub push (`infoveri-frontend`), Kustomize image tag update, `kubectl -n webapps rollout status deployment/infoveri-frontend`, and Slack notification.

---

## 6. Rollback

```bash
# Roll back backend to previous revision
kubectl -n webapps rollout undo deployment/infoveri-backend
kubectl -n webapps rollout status deployment/infoveri-backend

# Roll back frontend to previous revision
kubectl -n webapps rollout undo deployment/infoveri-frontend
kubectl -n webapps rollout status deployment/infoveri-frontend
```

---

## 7. Logs & Monitoring

### Reading Logs
```bash
kubectl -n webapps logs -l app=infoveri-backend --tail=100 -f
kubectl -n webapps logs -l app=infoveri-frontend --tail=100 -f
```

### Metrics (Prometheus & Grafana)
- `infoveri-backend` exposes `/actuator/prometheus` and includes `prometheus.io/scrape: "true"` pod annotations.
- **Note**: `/actuator/**` (other than `/actuator/health/**`) requires `ROLE_ADMIN` JWT auth in `SecurityConfig.java`. Configure Prometheus scrape basic/bearer auth with a monitoring service account, or permit `/actuator/prometheus` only from the cluster CIDR if using unauthenticated pod scraping.
- Import standard **JVM (Micrometer)** and **Spring Boot** dashboards in Grafana.

---

## 8. Common Errors & Fixes

| Symptom | Cause | Fix |
|---|---|---|
| Backend pod `CrashLoopBackOff` on startup | Missing `infoveri-secrets` key or unreachable Supabase DB | Check `kubectl -n webapps logs`; verify `DB_URL` (`?sslmode=require`) and `NetworkPolicy` egress ports `5432`/`6543`/`443`. |
| `startupProbe` / `readinessProbe` timeout | Slow JVM startup on `t3.medium` | Increase `startupProbe.failureThreshold` in `k8s/base/backend-deployment.yaml`. |
| `403` / CORS error in browser | `APP_CORS_ALLOWED_ORIGINS` mismatch | Ensure Ingress serves both `/` and `/api` on the same domain, or update `APP_CORS_ALLOWED_ORIGINS` in `k8s/base/configmap.yaml`. |
| Trivy fails build on base image CVE | Unpatched OS package | Rebuild with latest base tag, or document reviewed exception in `dms-backend/.trivyignore`. |

---

## 9. Security & Cost Checklist

- [ ] **No secrets in Git**: `infoveri-secrets` created via `kubectl` / Jenkins credentials; `k8s/**/secret.yaml` is git-ignored.
- [ ] **Least-privilege IAM & RBAC**: Jenkins uses scoped EKS + Docker Hub credentials; no `AdministratorAccess`.
- [ ] **Non-root containers**: Both `infoveri-backend` (UID 100) and `infoveri-frontend` (UID 101) run with `readOnlyRootFilesystem: true` and dropped capabilities.
- [ ] **HTTPS enforced**: ALB redirects HTTP (80) to HTTPS (443) with ACM certificate.
- [ ] **Image scanning**: Trivy blocks `HIGH` and `CRITICAL` CVEs before push.
- [ ] **Cost control**: Scale down deployments (`kubectl -n webapps scale deploy --all --replicas=0`) or delete the EKS node group/cluster after demos.

---

## 10. "Fill These In" Placeholders

| Placeholder | File(s) | What to Put |
|---|---|---|
| `DOCKERHUB_USER_PLACEHOLDER` | `dms-backend/Jenkinsfile`, `scripts/deploy-frontend.sh`, `k8s/base/*-deployment.yaml`, `k8s/overlays/prod/kustomization.yaml` | Your Docker Hub username or org |
| `ACM_CERT_ARN_PLACEHOLDER` | `k8s/base/ingress.yaml` | AWS ACM certificate ARN in `us-east-1` |
| `app.infoveri.example.com` | `k8s/base/ingress.yaml`, `k8s/base/configmap.yaml` | Your production domain |
| `EKS-1` / `us-east-1` | `dms-backend/Jenkinsfile`, `docs/DEPLOYMENT.md` | Confirm your EKS cluster name and region |
| `dockerhub-credentials`, `aws-eks-deploy-creds`, `slack-token`, `JDK21`, `SonarQube` | `dms-backend/Jenkinsfile` | Jenkins credential IDs and tool/server names |
