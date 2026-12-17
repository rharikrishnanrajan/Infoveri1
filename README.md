# Infoveri

Infoveri is a legal document management and chain-of-custody platform consisting of a React (Vite) single-page frontend and a Spring Boot 4.x REST API backend backed by Supabase (PostgreSQL + private `documents` storage bucket).

## Folder Map

```text
Infoveri/
  frontend/                 React 19 + Vite SPA (talks only to /api)
  dms-backend/              Spring Boot 4.2.0 REST API (JDK 21, Maven wrapper)
  k8s/                      Kustomize base and overlays (prod/dev) for AWS EKS
  scripts/                  Local dev, build, and manual frontend deploy scripts
  docs/                      Deployment guide, project prompts, progress, and UI references
    DEPLOYMENT.md            AWS EKS, Jenkins, SonarQube, and operations guide
    PROGRESS.md              Project implementation history
    reference/               UI reference screenshots
    jenkins/                 Optional frontend pipeline stage snippet
    prompts/                 Backend, frontend, and monorepo prompt references
  docker-compose.yml        Local container stack (frontend + backend)
```

## Prerequisites

- **JDK 21** (required for backend builds, Docker, and Jenkins)
- **Node.js LTS** (v22+ recommended) and `npm`
- **Docker** (with Docker Compose v2)
- **kubectl** (with built-in Kustomize) for Kubernetes validation/deployment

## Running Locally

### Option 1: Native Dev Servers

1. Copy environment templates and fill in your Supabase and JWT values:
   ```powershell
   # Windows PowerShell
   Copy-Item dms-backend\.env.example dms-backend\.env
   Copy-Item frontend\.env.example frontend\.env.local
   ```
   ```bash
   # Linux / macOS
   cp dms-backend/.env.example dms-backend/.env
   cp frontend/.env.example frontend/.env.local
   ```
2. Start both servers (Vite proxies `/api` to `http://localhost:8080`):
   ```powershell
   # Windows PowerShell (opens two terminal windows)
   .\scripts\dev.ps1
   ```
   ```bash
   # Linux / macOS
   ./scripts/dev.sh
   ```
   Or run them manually in separate terminals:
   ```powershell
   # Terminal 1 (Backend on :8080)
   cd dms-backend
   .\mvnw.cmd spring-boot:run   # or ./mvnw spring-boot:run on Linux/macOS

   # Terminal 2 (Frontend on :5173)
   cd frontend
   npm ci
   npm run dev
   ```

### Option 2: Docker Compose

```powershell
# Ensure dms-backend/.env (or root .env) has DB_URL, DB_USERNAME, DB_PASSWORD, SUPABASE_SECRET_KEY, JWT_SECRET
docker compose up --build
```

- Frontend: `http://localhost:8081`
- Backend API: `http://localhost:8080/api`
- Backend Health: `http://localhost:8080/actuator/health`

### Build & Test Everything

```powershell
# Windows PowerShell
.\scripts\build-all.ps1
```
```bash
# Linux / macOS
./scripts/build-all.sh
```

## Scripts

| Script | Platform | Purpose |
|---|---|---|
| `scripts/dev.ps1` / `scripts/dev.sh` | Windows / Unix | Starts backend (`:8080`) and frontend (`:5173`) dev servers |
| `scripts/build-all.ps1` / `scripts/build-all.sh` | Windows / Unix | Runs backend Maven verify and frontend install, lint, test, and build |
| `scripts/deploy-frontend.sh` | Unix / Git Bash | Builds, pushes, and deploys the frontend Docker image to EKS |

## AI Agent Skills

Agent skills are locked in `skills-lock.json` with `.agents/skills/` as the local source of truth (`.claude/skills/` and `.kiro/skills/` link to `.agents/skills/` via directory junctions and are gitignored).

## Environment Variables

| Variable | Used by | Notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | backend | `dev` locally, `prod` in Kubernetes |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | backend | Supabase Session pooler (`jdbc:postgresql://...?sslmode=require`) |
| `SUPABASE_URL`, `SUPABASE_SECRET_KEY`, `SUPABASE_BUCKET` | backend | Secret key is server-side only |
| `JWT_SECRET` | backend | At least 32 random bytes, base64 |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | backend | First-run admin bootstrap; remove afterwards |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | backend | Optional in `dev` |
| `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS` | backend | Used for email links and CORS |
| `VITE_API_BASE_URL` | frontend (build time) | `/api` with Vite proxy or production ingress; `http://localhost:8080/api` for direct local calls |

## Deployment

- **Backend CI/CD**: Automated via `dms-backend/Jenkinsfile` on changes under `dms-backend/**` (build, JUnit, SonarQube, Docker build, Trivy scan, push, EKS Kustomize deploy, smoke test, Slack notify).
- **Frontend Deploy**: Manual via `scripts/deploy-frontend.sh`.
- **Frontend CI example**: Optional stage snippet in [docs/jenkins/FRONTEND_PIPELINE_SNIPPET.groovy](docs/jenkins/FRONTEND_PIPELINE_SNIPPET.groovy).
- **Full Guide**: See [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) for EKS setup, secrets creation, ingress/ACM configuration, rollback, monitoring, and the "Fill these in" checklist.
