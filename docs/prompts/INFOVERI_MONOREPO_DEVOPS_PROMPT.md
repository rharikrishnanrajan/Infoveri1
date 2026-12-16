# Prompt: Organize the Infoveri project folder and build the deployment (Docker, Kubernetes, Jenkins)

Paste everything below into your AI coding tool (Claude Code, Cursor, Copilot Chat or similar) with **`D:\Infoveri`** open as the workspace root.

---

## Role and goal

You are a senior DevOps and full-stack engineer. Organize the **Infoveri** project folder so the React frontend and the Spring Boot backend work together cleanly, and build the deployment: Dockerfiles, `.dockerignore` files, Kubernetes manifests and a Jenkinsfile. Work step by step, keep everything that already works, and explain what you change.

## Project layout

```
D:\Infoveri\
  frontend\       React JS app (Vite)
  dms-backend\    Spring Boot 4.x Java backend (Maven wrapper), base package com.legaldms.dmsbackend
```

These two folders already exist. You will add, at the root and inside them:

```
D:\Infoveri\
  .gitignore  .gitattributes  .editorconfig  README.md  docker-compose.yml
  docs\DEPLOYMENT.md
  scripts\                       local and deploy helper scripts
  k8s\                           Kubernetes manifests (Kustomize base and overlays)
  frontend\Dockerfile  frontend\.dockerignore  frontend\nginx.conf  frontend\.env.example
  dms-backend\Dockerfile  dms-backend\.dockerignore  dms-backend\Jenkinsfile  dms-backend\.env.example
```

## What the system is

- **Frontend:** React (Vite) single-page app. It talks only to the backend API, never to Supabase.
- **Backend:** Spring Boot REST API under `/api`, JWT authentication. It connects to **Supabase** (Postgres through the pooler, and the private `documents` storage bucket with a secret key). The database schema already exists; do not touch it.
- **Hosting target:** AWS **EKS** (Kubernetes). Existing infrastructure from my earlier project to follow as a pattern, and to confirm with me before assuming:
  - EKS cluster `EKS-1` in `us-east-1`, managed node group of `t3.medium` nodes (2 to 4 nodes), namespace `webapps`
  - Jenkins on an Amazon Linux 2 EC2 instance, SonarQube as a container on port 9000, GitLab webhooks, Docker Hub as the image registry, Slack notifications, Prometheus and Grafana installed with Helm
  - Put every cluster, registry, namespace and credential name in one clearly marked place (`environment` block or variables), as placeholders where you are unsure.

## Step 0: inspect first (no changes yet)

Read both folders and give me a short report:
- Frontend: framework and versions, package manager, scripts in `package.json`, how the API base URL is configured, routes, build output folder.
- Backend: Spring Boot and Java versions, `pom.xml` dependencies, `application.properties` and profiles, controllers and the base path, CORS and security configuration, health endpoints.
- **API alignment:** compare the frontend `api/` modules with the backend controllers. List every mismatch (path, method, field name, status code). Fix trivial mismatches on the frontend side; list the bigger ones for me to decide.
- Anything that would block containerizing or deploying (hardcoded URLs, `localhost` values, secrets in files, missing health endpoints, Java version mismatch).

## Part A: Repository hygiene

1. **Root `.gitignore`** covering: `node_modules/`, `dist/`, `target/`, `.env` and `.env.*` (but keep `*.example`), IDE folders (`.idea/`, `.vscode/` except shared settings), OS files, logs, `*.log`, `.mvn/wrapper/maven-wrapper.jar` only if not needed, Kubernetes real secret files (`k8s/**/secret.yaml`, `*.secret.yaml`), local kubeconfig files. Check that no secret is already tracked; if one is, tell me and explain how to remove it from history.
2. **`.gitattributes`** (line endings: `* text=auto`, `*.sh text eol=lf`, `Jenkinsfile text eol=lf`, `*.yaml text eol=lf`, `mvnw text eol=lf`, `*.cmd text eol=crlf`) so Docker and Jenkins on Linux don't break on Windows line endings.
3. **`.editorconfig`** with sensible defaults per file type.
4. **Root `README.md`:** what Infoveri is, the folder map, prerequisites (JDK 21, Node LTS, Docker), how to run each part locally, how to run both with Docker Compose, the environment variables table, how to deploy, and links to `docs/DEPLOYMENT.md`.
5. **`.env.example`** in each service folder, listing every variable with an empty or example value and a one-line comment. Never put real values anywhere.
6. **Consistent Java version:** the backend must build and run on **JDK 21** (set `<java.version>21</java.version>`), because Docker and Jenkins will use 21. Report anything that needs a Java 22+ feature.

### Environment variables (single source of truth, document in README)

| Variable | Used by | Notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | backend | `dev` locally, `prod` in Kubernetes |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | backend | Supabase Session pooler, `jdbc:postgresql://...?sslmode=require` |
| `SUPABASE_URL`, `SUPABASE_SECRET_KEY`, `SUPABASE_BUCKET` | backend | secret key is server-side only |
| `JWT_SECRET` | backend | at least 32 random bytes, base64 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | backend | first-run admin bootstrap, remove afterwards |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | backend | optional in dev |
| `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS` | backend | used for email links and CORS |
| `VITE_API_BASE_URL` | frontend (build time) | `http://localhost:8080/api` in dev, `/api` in production (same origin through the ingress) |

## Part B: Local development

- **Vite dev proxy** (optional but preferred): proxy `/api` to `http://localhost:8080` so the frontend can use `VITE_API_BASE_URL=/api` in dev too.
- **`docker-compose.yml`** at the root running `backend` (port 8080) and `frontend` (port 5173 or 8081 through Nginx), using `env_file` entries pointing to the git-ignored `.env` files. There is no database container: the database is Supabase.
- **`scripts/`:** `dev.ps1` (starts backend and frontend for Windows PowerShell), `build-all.ps1` (builds both and runs tests), and `deploy-frontend.sh` (see Part E). Keep scripts short and commented.

## Part C: Docker

### Backend: `dms-backend\Dockerfile` and `dms-backend\.dockerignore`
- Multi-stage. Build stage on a **JDK 21** image using the Maven wrapper (`./mvnw -B -DskipTests package`, with dependency caching by copying `pom.xml` and `.mvn` first). Runtime stage on `eclipse-temurin:21-jre-alpine` (pin a specific tag).
- Non-root user, `EXPOSE 8080`, `ENTRYPOINT ["java","-jar","/app/app.jar"]`, container-aware JVM flags (`-XX:MaxRAMPercentage=75`), and a `HEALTHCHECK` that uses the actuator health endpoint.
- **Build context is `dms-backend/`.** `.dockerignore` excludes: `target/`, `.git`, `.idea`, `.vscode`, `*.md`, `.env*`, `*.log`, `Dockerfile`, `.dockerignore`, `Jenkinsfile`, test reports.

### Frontend: `frontend\Dockerfile`, `frontend\.dockerignore`, `frontend\nginx.conf`
- Multi-stage: Node LTS build (`npm ci`, `npm run build`, with `VITE_API_BASE_URL` passed as a build argument, default `/api`), then **`nginxinc/nginx-unprivileged`** (pin a tag) listening on **8080**, so the container runs as non-root.
- `nginx.conf`: SPA fallback to `index.html`, long cache for hashed assets and no-cache for `index.html`, gzip, security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, a reasonable `Content-Security-Policy` that allows the API origin), and a `/healthz` location that returns 200.
- `.dockerignore`: `node_modules`, `dist`, `.git`, `.env*`, `*.md`, `coverage`, IDE folders, `Dockerfile`, `.dockerignore`.

### Rules for both images
- No secrets in images, build args or layers. Only non-secret config (like the API base path) may be baked in.
- Pin base image tags (no `latest`). Keep images small.
- Verify both build and run locally (`docker build`, `docker run`) and report image sizes.

## Part D: Kubernetes (`k8s\`)

Use **Kustomize** with `k8s/base` and `k8s/overlays/prod` (and an optional `dev` overlay). Namespace `webapps` (confirm with me).

**Backend** (`infoveri-backend`):
- Deployment: 2 replicas, rolling update (`maxUnavailable: 0`), container port 8080, `envFrom` a ConfigMap and a Secret, `SPRING_PROFILES_ACTIVE=prod`.
- Probes: readiness `/actuator/health/readiness`, liveness `/actuator/health/liveness`, and a startup probe (Spring Boot starts slowly).
- Resources suited to `t3.medium` nodes (for example requests 250m CPU and 512Mi, limits 1 CPU and 1Gi; tune if the app needs more).
- Security context: non-root, `allowPrivilegeEscalation: false`, drop all capabilities, `readOnlyRootFilesystem: true` with an `emptyDir` for `/tmp`.
- Service (ClusterIP, port 80 to 8080). HorizontalPodAutoscaler (2 to 4 replicas, 70% CPU). PodDisruptionBudget. Prometheus scrape annotations for `/actuator/prometheus`.

**Frontend** (`infoveri-frontend`):
- Deployment: 2 replicas, port 8080, probe on `/healthz`, small resource requests, same hardened security context (with `emptyDir` volumes for the Nginx writable paths).
- Service (ClusterIP).

**Ingress:** one Ingress with **path routing**: `/api` to the backend service and `/` to the frontend service, so the browser talks to one origin (no CORS needed in production). Use the **AWS Load Balancer Controller** (ALB) annotations, with an HTTPS listener and an ACM certificate ARN placeholder, and redirect HTTP to HTTPS. Add a short comment on the simpler fallback for a quick demo: a Service of type `LoadBalancer` for the frontend (as in my earlier project).

**Config and secrets:**
- ConfigMap `infoveri-config` for non-secret values (`SPRING_PROFILES_ACTIVE`, `SUPABASE_URL`, `SUPABASE_BUCKET`, `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS`, `MAIL_FROM`).
- **Secret `infoveri-secrets` is never committed with real values.** Provide `k8s/secrets.example.yaml` with empty placeholders for `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SUPABASE_SECRET_KEY`, `JWT_SECRET`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, plus a script or documented command to create it from environment variables or Jenkins credentials (`kubectl create secret generic ... --from-literal`). The real secret file is git-ignored.
- Optional: a **NetworkPolicy** (default deny, allow ingress controller to the pods, allow the backend egress to the internet on 443 and 5432/6543 for Supabase and SMTP). Include it only if it won't break outbound access to Supabase; explain the choice.

Validate with `kubectl kustomize k8s/overlays/prod` and `kubectl apply --dry-run=client -k k8s/overlays/prod`. Image names and tags are set through Kustomize `images:` so the pipeline only changes a tag.

## Part E: Jenkins: backend only

The Jenkinsfile **covers only the backend folder `dms-backend`**. The frontend is **not** part of this pipeline.

**File:** `dms-backend\Jenkinsfile` (declarative). Jenkins job type: *Pipeline from SCM* (or Multibranch), repository root `D:\Infoveri` pushed to GitLab, **Script Path `dms-backend/Jenkinsfile`**, so every `sh` step runs inside `dir('dms-backend')`.

**Trigger:** GitLab webhook (Generic Webhook Trigger or GitLab plugin, as in my earlier setup). The build should only run for changes under `dms-backend/**`: use a `when { changeset "dms-backend/**" }` guard (or an equivalent path filter), and skip cleanly with a log message otherwise.

**Environment block (placeholders to fill):** `REGISTRY` (Docker Hub user or org), `IMAGE_NAME=infoveri-backend`, `K8S_NAMESPACE=webapps`, `AWS_REGION=us-east-1`, `EKS_CLUSTER=EKS-1`, `SONAR_PROJECT_KEY=infoveri-backend`. Image tag: `${BUILD_NUMBER}-${GIT_COMMIT.take(7)}`.

**Stages:**
1. **Checkout** and print what changed.
2. **Build and test:** `./mvnw -B clean verify` with JDK 21 (Jenkins tool name as a placeholder). Publish JUnit results.
3. **SonarQube analysis** (`withSonarQubeEnv`) and a **quality gate** wait that fails the build on a failed gate.
4. **Docker build** from `dms-backend/` using `dms-backend/Dockerfile`.
5. **Trivy scan** of the image: fail on HIGH or CRITICAL vulnerabilities (with a documented way to allow a reviewed exception through a `.trivyignore`).
6. **Push** to the registry using Jenkins credentials (`dockerhub-credentials` placeholder), tags `<buildtag>` and `latest` only for the main branch.
7. **Deploy to EKS (main branch only):** update the kubeconfig (`aws eks update-kubeconfig`), set the backend image tag through Kustomize, `kubectl apply -k k8s/overlays/prod`, and wait with `kubectl rollout status deployment/infoveri-backend --timeout=300s`. On failure, run `kubectl rollout undo` and fail the build.
8. **Smoke test:** call the backend health endpoint through the ingress or with `kubectl exec`/port-forward and fail if it is not UP.
9. **Post:** Slack notification (channel as a placeholder, credentials id `slack-token`) on success, failure and unstable, with the build URL and image tag; clean the workspace and remove local images.

**Rules for the Jenkinsfile:**
- Use `sh` (Jenkins runs on Linux), not `bat`.
- No secrets in the file; use `withCredentials`, and never echo them (`set +x` around secret use).
- `options { timestamps(); disableConcurrentBuilds(); buildDiscarder(logRotator(numToKeepStr: '20')) }` and a pipeline timeout.
- Least privilege: the Jenkins user is in the `docker` group (no `chmod 777 /var/run/docker.sock`), and the AWS access for deploys is a scoped IAM role limited to the cluster and registry actions needed (not AdministratorAccess). Say in `docs/DEPLOYMENT.md` exactly what Jenkins needs (Kubernetes RBAC for the `webapps` namespace, tools: JDK 21, Docker, kubectl, kustomize or `kubectl -k`, Trivy, AWS CLI).

**Frontend deployment (manual for now):** write `scripts/deploy-frontend.sh` that builds the frontend image, pushes it, sets the tag in the prod overlay and applies it, and document it. **Do not create a frontend Jenkinsfile or a frontend stage.** In `docs/DEPLOYMENT.md`, add one short section "Adding the frontend to CI later" that explains what to copy from the backend pipeline.

## Part F: Documentation (`docs/DEPLOYMENT.md`)

Write it for someone who has not seen the project: architecture diagram in text, prerequisites, one-time cluster setup (namespace, secrets, ingress controller, certificate), first deployment, normal deployment through Jenkins, manual frontend deployment, how to roll back, how to read logs (`kubectl logs`), how to see metrics (Prometheus and Grafana), common errors and fixes, and a **security checklist** (secrets, IAM scope, security groups and open ports, HTTPS, image scanning, cost: scale down or delete the cluster after demos).

## Order of work

1. **Step 0 report** (inspection and API alignment). Continue unless the report finds a blocker.
2. **Part A** (repo hygiene) and **Part B** (local development).
3. **Part C** (Dockerfiles and `.dockerignore`), then build and run both images locally and report.
4. **Part D** (Kubernetes) with dry-run validation.
5. **Part E** (Jenkinsfile for the backend, frontend deploy script).
6. **Part F** (documentation).

After each step: run the relevant checks (`npm run build`, `.\mvnw clean verify`, `docker build`, `kubectl kustomize`, a Jenkinsfile syntax check if available), show me the results, and summarize what changed and what I need to do by hand (for example creating Jenkins credentials or the ACM certificate). Stop and ask me if something conflicts with what I described, rather than guessing silently.

## Rules

- Do not change application behavior or the database. Config and deployment files only, plus the small fixes listed in Step 0.
- Never commit secrets. Never print secrets in logs, scripts or documentation.
- Do not use `latest` tags for base images or for deployments.
- Keep Windows (PowerShell) and Linux (bash) instructions both correct, since I develop on Windows and deploy to Linux.
- Keep every new file small, commented where it is not obvious, and consistent in naming (`infoveri-backend`, `infoveri-frontend`, namespace `webapps`).
- If you are unsure about a value (registry name, account ID, certificate ARN, cluster name), use a clearly marked placeholder and list it in a "Fill these in" table at the end of your report.

## Done when

- `npm run build` (frontend) and `.\mvnw clean verify` (backend) pass from a clean checkout.
- `docker compose up --build` runs both services locally, and the frontend can log in through the backend.
- Both images build, run as non-root, and pass health checks. `.dockerignore` files keep secrets and build output out of the images.
- `kubectl kustomize k8s/overlays/prod` renders valid manifests and the dry-run apply succeeds.
- `dms-backend/Jenkinsfile` runs the full backend flow (build, test, Sonar, scan, push, deploy, smoke test, notify) and triggers only for changes in `dms-backend/`.
- The frontend can be deployed with the documented script, and no Jenkins stage exists for it.
- The README and `docs/DEPLOYMENT.md` let a new person set everything up, and the "Fill these in" table lists every placeholder.
