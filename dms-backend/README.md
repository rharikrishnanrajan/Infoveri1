# Infoveri Backend (`dms-backend`)

Spring Boot backend for **Infoveri**, a secure document management system for legal and investigation documents: cases, evidence versions, approvals, legal holds, sharing, full-text search, notifications and an append-only, hash-chained audit trail.

## Technology

- Spring Boot 4.2.0, Spring Security 7, Spring Data JPA / Hibernate 7, Spring Web MVC, Bean Validation, Actuator + Prometheus
- PostgreSQL on Supabase (schema managed outside the app: `ddl-auto=validate`, `open-in-view=false`, Flyway disabled)
- Supabase Storage private bucket through its REST API (server-side secret key only)
- JWT authentication (HS256, `jjwt` 0.13.x)
- Apache Tika (`tika-core`) for server-side MIME detection
- springdoc OpenAPI / Swagger UI 3.x
- Build target: Java 21 (`.\mvnw`, Maven wrapper included)

## Prerequisites

- JDK 21 or newer installed and `JAVA_HOME` set
- Network access to the existing Supabase Postgres database and the `documents` Storage bucket
- All database tables, enum types and triggers already created (this app never creates or alters schema objects)

## Environment variables

All secrets come from environment variables; nothing sensitive is committed. `.env.example` lists the variable names with empty values. **Spring Boot does not load a `.env` file automatically** — set these variables in your shell, IDE run configuration or secrets manager. `.env` is ignored by Git.

| Variable | Required | Description |
|---|---|---|
| `DB_URL` | yes | JDBC URL, e.g. `jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require` |
| `DB_USERNAME` | yes | Database user (`postgres.<project-ref>` for the Supabase pooler) |
| `DB_PASSWORD` | yes | Database password |
| `SUPABASE_SECRET_KEY` | yes | Supabase **secret** key (`sb_secret_...`); server-side only, never expose to the frontend |
| `JWT_SECRET` | yes | Base64-encoded random secret decoding to at least 32 bytes (used for HS256) |
| `ADMIN_EMAIL` | no | Bootstrap admin email (only used when the `users` table is empty) |
| `ADMIN_PASSWORD` | no | Bootstrap admin password (only used when the `users` table is empty) |
| `SWAGGER_ENABLED` | no | `true` (default in `dev`) or `false` (default in `prod`) to disable Swagger UI/OpenAPI |
| `FRONTEND_URL` | no | Base URL of the React frontend (default `http://localhost:5173`) |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated allowed CORS origins (default `http://localhost:5173`) |
| `FRONTEND_RESET_PASSWORD_URL` | no | Base URL used to build the password-reset link (default `${FRONTEND_URL}/reset-password`) |
| `SMTP_HOST` | no | SMTP server hostname (blank logs links in `dev` mode) |
| `SMTP_PORT` | no | SMTP port (default `587`) |
| `SMTP_USERNAME` | no | SMTP username |
| `SMTP_PASSWORD` | no | SMTP password |
| `MAIL_FROM` | no | Sender address (default `no-reply@infoveri.local`) |

Generate a JWT secret locally (PowerShell example, output is a new random secret — do not commit it):

```powershell
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[Convert]::ToBase64String($bytes)
```

Set the variables in PowerShell before starting the app:

```powershell
$env:DB_URL           = "jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require"
$env:DB_USERNAME      = "postgres.<project-ref>"
$env:DB_PASSWORD      = "<database-password>"
$env:SUPABASE_SECRET_KEY = "<supabase-secret-key>"
$env:JWT_SECRET       = "<base64-jwt-secret>"
$env:ADMIN_EMAIL      = "admin@example.com"
$env:ADMIN_PASSWORD   = "<strong-admin-password>"
```

The fixed Supabase project URL (`https://ntdsuvyoescwyzscdbpz.supabase.co`), bucket (`documents`), JWT expiry (60 minutes), CORS origin (`http://localhost:5173`) and upload limit (50 MB) are configured in `src/main/resources/application.properties`.

## Run

From `dms-backend`:

```powershell
.\mvnw spring-boot:run
```

On startup Hibernate only validates the existing schema (`spring.jpa.hibernate.ddl-auto=validate`). The app connects to the database and validates all 14 entity mappings before serving requests.

### First admin bootstrap

When the `users` table is empty **and** both `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set, an ACTIVE `ADMIN` user is created on startup and an `ADMIN_BOOTSTRAP` audit entry is written. If users already exist or either variable is missing/blank, nothing happens. Remove or rotate `ADMIN_PASSWORD` after the first login.

### Health and metrics

- `GET /actuator/health` (public), including `GET /actuator/health/liveness` and `GET /actuator/health/readiness`
- `GET /actuator/info` and `GET /actuator/prometheus` (require a valid Bearer token)

## Call the API from Swagger UI

1. Start the backend with `SWAGGER_ENABLED=true` (default).
2. Log in once to obtain a token:

   ```powershell
   $login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
     -ContentType "application/json" `
     -Body (@{ identifier = "admin@example.com"; password = "<admin-password>" } | ConvertTo-Json)
   $token = $login.token
   ```

   `identifier` accepts an email address or a badge ID; `email` and `badgeId` are accepted JSON aliases for the login body.
3. Open `http://localhost:8080/swagger-ui.html`. Swagger paths are ADMIN-only (the API docs URLs return 403 for other roles and 404 when `SWAGGER_ENABLED=false`).
4. If you already have an admin token, click **Authorize** in Swagger UI and paste it into the `bearerAuth` field (no `Bearer ` prefix is needed for the HTTP bearer scheme; Swagger adds it).
   To get a token through Swagger itself, call `POST /api/auth/login`, copy the `token` from the response, then click **Authorize**.
5. All protected endpoints send `Authorization: Bearer <token>`.

## API overview

Base path `/api`. All request/response bodies are JSON DTO records (no JPA entities are exposed). Errors use one shape: `{ "timestamp", "status", "error", "message", "path" }`. List endpoints are paginated (`page`, `size`).

### Authentication and users

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/auth/login` | public | Email or badge ID + password; BCrypt; rejects DISABLED/INVITED users; 5 failures locks for 15 minutes; audits success and failure |
| `GET` | `/api/auth/me` | authenticated | Current user profile |
| `POST` | `/api/auth/forgot-password` | public | Always generic response; reset token is random, only SHA-256 hash stored, 30-minute expiry; reset link is logged to console |
| `POST` | `/api/auth/reset-password` | public | Single-use reset token + new password |
| `GET` | `/api/users` | ADMIN | Paged; filter by `search`, `role`, `status`, `departmentId` |
| `POST` | `/api/users` | ADMIN | Invite user (status `INVITED`) |
| `PUT` | `/api/users/{userId}` | ADMIN | Update full name, role, status, department, badge ID |
| `GET` | `/api/users/me` | authenticated | Current profile |
| `PUT` | `/api/users/me` | authenticated | Update name/badge/department, or change password (`currentPassword` + `newPassword`) |
| `PUT` | `/api/users/me/signing-key` | authenticated | Store X.509 RSA or EC public key (raw base64 or PEM) and fingerprint |
| `GET` | `/api/departments` | authenticated | List departments |
| `POST` | `/api/departments` | ADMIN | Create department |

### Cases and members

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/cases` | ADMIN, INVESTIGATING_OFFICER, PROSECUTOR | Unique `caseNumber`, lead officer; creator is added as EDIT member when not lead/admin |
| `GET` | `/api/cases` | authenticated | Paged; `status`, `q`; only cases the caller can access |
| `GET` | `/api/cases/{caseId}` | case access | Lead officer, member, ADMIN or AUDITOR; denial is audited |
| `PUT` | `/api/cases/{caseId}` | EDIT-level case access | Title, description, classification, lead officer |
| `PATCH` | `/api/cases/{caseId}/status` | EDIT-level case access | Sets/clears `closedAt` |
| `GET` | `/api/cases/{caseId}/members` | case access | Paged |
| `POST` | `/api/cases/{caseId}/members` | EDIT-level case access | Add member with `VIEW`, `COMMENT`, `UPLOAD` or `EDIT` |
| `PUT` | `/api/cases/{caseId}/members/{userId}` | EDIT-level case access | Change member access |
| `DELETE` | `/api/cases/{caseId}/members/{userId}` | EDIT-level case access | Remove member (not the lead officer) |

### Documents and versions

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/cases/{caseId}/documents` | UPLOAD-level case access + classification gate | `multipart/form-data`: `file` + `title`, `docType`, `classification`, optional `tags`, `retentionPolicyId` |
| `GET` | `/api/cases/{caseId}/documents` | case access | Paged; SECRET documents hidden without the classification gate |
| `GET` | `/api/documents/{documentId}` | document read access | Metadata, current version, versions, approval status, active legal hold |
| `PUT` | `/api/documents/{documentId}` | EDIT-level case access | Update title, `docType`, `classification`, `tags`, `retentionPolicyId`; blocked while under an active legal hold |
| `GET` | `/api/documents/{documentId}/versions` | document read access | Paged, newest first |
| `POST` | `/api/documents/{documentId}/versions` | UPLOAD-level case access + classification gate | `multipart/form-data` with `file`; blocked while under an active legal hold |
| `GET` | `/api/documents/{documentId}/versions/{versionId}/download` | document read access | Streams through the backend, audits the download, sets attachment filename and stored MIME type |
| `GET`/`POST` | `/api/documents/{documentId}/versions/{versionId}/verify` | document read access | Re-reads the stored object, recomputes SHA-256, records the result in the audit log |
| `POST` | `/api/documents/{documentId}/versions/{versionId}/signature` | UPLOAD-level case access, non-AUDITOR, classification gate | Body `{ "signature": "<base64>" }`; verifies against the caller's stored public key (SHA256withRSA or SHA256withECDSA) before saving `signature`, `signed_by`, `signed_at` |

Access levels are hierarchical: `VIEW` (read), `COMMENT` (read + comments), `UPLOAD` (plus documents/versions/signing), `EDIT` (plus metadata edits, team management, shares, approvals, legal holds). All of these rules live in `AccessPolicy`.

### Collaboration, holds and notifications

| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/documents/{documentId}/shares` | EDIT-level case access | Body `sharedWith`, `access` (`VIEW` or `COMMENT`), optional future `expiresAt`; notifies the target |
| `GET` | `/api/documents/{documentId}/shares` | EDIT-level case access | All shares for the document |
| `GET` | `/api/shares/shared-with-me` | authenticated | Paged active shares (not revoked, not expired) |
| `DELETE` | `/api/shares/{shareId}` | sharer or EDIT-level case access | Revokes the share; idempotent |
| `GET` | `/api/documents/{documentId}/comments` | document read access | Paged |
| `POST` | `/api/documents/{documentId}/comments` | COMMENT-level access or COMMENT share | Body `{ "body": "..." }` |
| `POST` | `/api/documents/{documentId}/approvals` | EDIT-level case access | Body `{ "versionId": optional, "reviewerId": required }`; reviewer must be an active PROSECUTOR/COURT_CLERK/ADMIN; notifies reviewer |
| `GET` | `/api/approvals/pending` | authenticated | Pending approvals assigned to the caller |
| `POST` | `/api/approvals/{approvalId}/decision` | assigned reviewer with PROSECUTOR/COURT_CLERK/ADMIN role | Body `decision` (`APPROVED`/`REJECTED`) + `comment` (required for rejection); updates `documents.approval_status`, notifies requester, audits |
| `POST` | `/api/documents/{documentId}/legal-holds` | EDIT-level case access | Body `{ "reason": "..." }`; only one active hold per document |
| `POST` | `/api/documents/{documentId}/legal-holds/release` | EDIT-level case access | Releases the active hold |
| `GET` | `/api/retention-policies` | authenticated | List retention policies |
| `POST` | `/api/retention-policies` | ADMIN | Create policy (`name`, `appliesTo` non-empty list of document types, `retentionYears` and/or `keepUntilCaseClosed`) |
| `PUT` | `/api/retention-policies/{policyId}` | ADMIN | Update policy |
| `GET` | `/api/notifications` | authenticated | Caller's notifications, paged |
| `PUT` | `/api/notifications/{notificationId}/read` | authenticated | Mark one of the caller's notifications read |
| `POST` | `/api/notifications/read-all` | authenticated | Mark all of the caller's notifications read |

### Search, audit, dashboard and reports

| Method | Path | Access | Notes |
|---|---|---|---|
| `GET` | `/api/search` | authenticated | Query params: `q` (required), `caseId`, `type`, `classification`, `from`, `to` (ISO-8601 date/instant), paged. Uses PostgreSQL `websearch_to_tsquery('english', ...)` + `ts_rank` on `search_vector`, plus case-insensitive tag match; results filtered by the caller's case/classification/share scope |
| `GET` | `/api/audit` | ADMIN, AUDITOR | Paged audit list; filters `user` (email fragment or user UUID), `userId`, `action`, `caseId`, `entityId`, `from`, `to` |
| `GET` | `/api/audit/verify` | ADMIN, AUDITOR | Calls `public.verify_audit_chain()` and returns `{ "isValid", "firstBrokenId" }` |
| `GET` | `/api/dashboard` | authenticated | Active cases, accessible document count, caller's pending approvals/unread notifications, 10 recent documents (filtered by access scope) and recent activity |
| `GET` | `/api/reports/audit.csv` | ADMIN, AUDITOR | CSV audit export for optional `from`/`to` range; generating the report is audited |
| `GET` | `/api/reports/documents/{documentId}/chain-of-custody` | ADMIN, AUDITOR | JSON with document/versions, shares, comments, approvals, legal holds and document audit trail; generating the report is audited |

There are intentionally no endpoints to delete cases, documents or versions, and none to edit or delete `audit_log` rows or `document_versions` content. `audit_log` is written only through `AuditService` using `JdbcTemplate` (trigger fills `id`, `prev_hash`, `row_hash`).

## Document upload, hashing and storage

1. Requires UPLOAD-level case access and passes the SECRET classification gate for the chosen classification.
2. The multipart file is streamed once to a temporary file while SHA-256 is computed (`FileHashing.copyAndSha256`); the file is never loaded fully into memory.
3. Maximum size is 50 MB (enforced by Spring multipart limits and re-checked on the copied file). Tika inspects the actual bytes (filename only used as a container hint) and only these types are accepted: PDF, JPEG, PNG, plain text, legacy Word DOC and Word DOCX. OOXML archives are additionally verified to contain `word/document.xml` so an XLSX/PPTX renamed to `.docx` is rejected. Note: with `tika-core` alone, legacy OLE2 files (DOC/XLS/PPT) share the generic OLE2 magic type; a `.doc`-named OLE2 file is accepted as DOC, while other OLE2 files with non-`.doc` names are rejected.
4. The storage object path is `{caseId}/{documentId}/v{versionNo}/{sanitizedFileName}` (path separators, control characters and unsafe characters removed, length capped to 200 characters).
5. In one database transaction, the `documents` row (for new documents) and `document_versions` row are created, `current_version_id` is set and the audit entry is written. The file is uploaded to the private Supabase Storage bucket via `RestClient` with `Authorization: Bearer <secret>` and `apikey` headers before the version row is committed.
6. If a database step fails after the upload, the uploaded object is deleted best-effort so no orphan remains. If the upload fails, the transaction rolls back and nothing is written to the database. Temporary files are always deleted.

`StorageService` is an interface (`upload`, `download`, `exists`, `delete`); `SupabaseStorageService` is the Supabase implementation and can be mocked in tests.

## Audit trail

Audit entries are written for logins (success and failure), admin bootstrap, user/department/retention changes, profile/password/signing-key changes, case and member changes, document upload/version upload/download/metadata update/integrity verification/signature, shares/revocations, comments, approval request/decision, legal holds, report generation and denied access to cases or documents. `details` contains relevant IDs, hashes and metadata — never file content, passwords, tokens or secrets. IP addresses are validated before being cast to `inet`.

## Tests

```powershell
.\mvnw clean verify
```

Current tests cover:

- `AccessPolicyTest` — all role, case access, classification, share, approval and signing rules
- `FileHashingTest`, `StoragePathsTest` — SHA-256 single-pass streaming and filename/path sanitization
- `JwtServiceTest` — JWT creation, validation, tampering, expiry and secret validation
- `SignatureVerifierTest` — RSA and ECDSA signature verification and key validation
- `DocumentMimeTest` — Tika MIME detection, OOXML content verification and rejection of unsupported/masquerading files
- `AuditQueryServiceTest` — audit `details` JSON parsing
- `AuthControllerTest` — login success/aliases, validation failure, invalid credentials and locked account JSON errors
- `CaseAccessControllerTest` — real security filter chain: 401 JSON without token, 403 JSON + `ACCESS_DENIED` audit entry for a user without case access, 200 for the lead officer
- `UserControllerSecurityTest` — verifies `@PreAuthorize` expressions delegating to `AccessPolicy`: non-admin gets 403, admin can list users, unauthenticated gets 401

The tests do not require a live database or Supabase connection (storage and repositories are mocked in web tests). Live `ddl-auto=validate` startup and end-to-end storage/audit checks require real credentials for the existing Supabase environment.

## Deployment (Docker, Kubernetes, Jenkins)

### Profiles
- `dev` (`application-dev.properties`): logs invite/reset links instead of sending SMTP mail (`app.mail.log-only=true`), Swagger UI enabled by default.
- `prod` (`application-prod.properties`): sends SMTP mail (`app.mail.log-only=false`), Swagger UI disabled by default (`SWAGGER_ENABLED=false`).

### Docker
Build and run from the repository root (`Infoveri/`):

```powershell
docker build -t infoveri-backend:latest .
docker run --rm -p 8080:8080 --env-file .env -e SPRING_PROFILES_ACTIVE=prod infoveri-backend:latest
```

### Kubernetes (`k8s/` in namespace `webapps`)
1. Copy `k8s/secret.yaml` (or create the secret via `kubectl create secret generic infoveri-backend-secret -n webapps ...`) and fill in real values for `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SUPABASE_SECRET_KEY`, `JWT_SECRET`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` — never commit real secrets.
2. Apply manifests:

```bash
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/deployment.yaml
kubectl apply -f k8s/service.yaml
kubectl apply -f k8s/hpa.yaml
```

### Network / Supabase Reachability from EKS
The backend pod connects **outbound** over the internet (via NAT Gateway / egress) to:
- Supabase Postgres pooler (`DB_URL`, port `5432` with `sslmode=require`)
- Supabase Storage REST API (`https://ntdsuvyoescwyzscdbpz.supabase.co`, port `443`)
- SMTP relay (`SMTP_HOST`, port `587`)

Required pod environment variables: `SPRING_PROFILES_ACTIVE`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SUPABASE_SECRET_KEY`, `JWT_SECRET`, `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`, `MAIL_FROM`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`.
