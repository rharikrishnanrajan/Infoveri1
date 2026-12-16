# Prompt: Build the complete Infoveri backend (Spring Boot)

This version replaces the earlier backend prompt. It adds an exact API contract (so the React frontend and the backend match), email, rate limiting and deployment (Docker, Kubernetes, Jenkins).

Paste everything below into your AI coding tool (Claude Code, Cursor, Copilot Chat or similar) with the `D:\dms-backend` project open. Save it as `PROMPT.md` in the project root if you want the tool to read it from there.

---

## Role and goal

You are a senior Java / Spring Boot engineer. Build the backend for **Infoveri**, a secure document management system for legal and investigation documents (cases, evidence, versions, approvals, audit trail). Work in the existing project in this folder. Do the work in the steps listed under "Order of work", and make sure the project compiles and starts after each step.

## Existing environment (do not change)

- Spring Boot **4.2.0**, Maven (use `.\mvnw`), Java (JDK 21 target), packaging Jar.
- Base package: `com.legaldms.dmsbackend`. Group `com.legaldms`, artifact `dms-backend`.
- Dependencies already present: Spring Web, Spring Security, Spring Data JPA, PostgreSQL driver, Validation, Actuator, Prometheus, Flyway, Lombok, DevTools. Add these if missing: `jjwt-api`, `jjwt-impl`, `jjwt-jackson` (0.12.x), `springdoc-openapi-starter-webmvc-ui` (a 3.x version that supports Spring Boot 4), `tika-core`. **Check that every version is compatible with Boot 4 / Spring Security 7 / Hibernate 7 / Jackson 3 before using it.** If an API differs from what you remember (package names, security configuration style), follow the Boot 4 documentation.
- The database is **Supabase Postgres, and the schema already exists**. Do NOT create or alter tables, types, triggers or functions, and do not use `ddl-auto=update` or `create`. Set `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false` and **`spring.flyway.enabled=false`**.
- The backend connects as the `postgres` role (row-level security does not apply to it).
- The React frontend is built separately. It calls only this backend. It never talks to Supabase directly.

## Configuration (environment variables only, no secrets in code or Git)

```properties
spring.datasource.url=${DB_URL}              # jdbc:postgresql://<pooler-host>:5432/postgres?sslmode=require
spring.datasource.username=${DB_USERNAME}    # postgres.ntdsuvyoescwyzscdbpz
spring.datasource.password=${DB_PASSWORD}
supabase.url=https://ntdsuvyoescwyzscdbpz.supabase.co
supabase.secret-key=${SUPABASE_SECRET_KEY}   # sb_secret_... (server only)
supabase.bucket=documents
app.jwt.secret=${JWT_SECRET}                 # at least 32 random bytes, base64
app.jwt.expiry-minutes=60
app.cors.allowed-origins=http://localhost:5173
app.bootstrap.admin-email=${ADMIN_EMAIL:}
app.bootstrap.admin-password=${ADMIN_PASSWORD:}
app.frontend-url=http://localhost:5173
spring.mail.host=${SMTP_HOST:}
spring.mail.port=${SMTP_PORT:587}
spring.mail.username=${SMTP_USERNAME:}
spring.mail.password=${SMTP_PASSWORD:}
app.mail.from=${MAIL_FROM:no-reply@infoveri.local}
```

Never log secrets, tokens or password hashes. Provide a `.env.example` listing the variable names with empty values, and make sure `.gitignore` excludes `.env`.

## Database schema (already created, map exactly)

Enums (Postgres named enums, store as strings in Java):
- `user_role`: ADMIN, INVESTIGATING_OFFICER, PROSECUTOR, COURT_CLERK, FORENSIC_ANALYST, AUDITOR
- `user_status`: ACTIVE, INVITED, DISABLED
- `classification_level`: PUBLIC, CONFIDENTIAL, SECRET
- `case_status`: UNDER_INVESTIGATION, CHARGE_SHEET_FILED, IN_COURT, CLOSED
- `document_type`: FIR, POLICE_REPORT, INVESTIGATION_RECORD, WITNESS_STATEMENT, CHARGE_SHEET, COURT_FILING, EVIDENCE_RECORD, FORENSIC_REPORT, LEGAL_NOTICE, JUDGMENT, MEMO, OTHER
- `access_level`: VIEW, COMMENT, UPLOAD, EDIT
- `approval_status`: NOT_REQUESTED, PENDING, APPROVED, REJECTED

Tables (all in schema `public`, ids are `uuid` with database default `gen_random_uuid()`, timestamps are `timestamptz`):

| Table | Columns |
|---|---|
| `departments` | id, name (unique), created_at |
| `users` | id, email (unique, case-insensitive), password_hash (nullable), full_name, badge_id (unique, nullable), role, department_id → departments, status (default INVITED), two_factor_enabled, signing_public_key, key_fingerprint, failed_login_count, last_login_at, created_at, updated_at |
| `retention_policies` | id, name (unique), applies_to `document_type[]`, retention_years (nullable), keep_until_case_closed, created_at |
| `cases` | id, case_number (unique), title, description, classification, status, lead_officer_id → users, created_by → users, created_at, updated_at, closed_at |
| `case_members` | (case_id, user_id) primary key, access, added_by, added_at |
| `documents` | id, case_id → cases, doc_type, title, classification, tags `text[]`, extracted_text, approval_status, retention_policy_id, current_version_id → document_versions, created_by, created_at, updated_at, **search_vector (generated tsvector: do not map for writing)** |
| `document_versions` | id, document_id, version_no (unique per document), storage_path (unique), file_name, mime_type, size_bytes, sha256 (64 lowercase hex), signature, signed_by, signed_at, uploaded_by, uploaded_at |
| `document_shares` | id, document_id, shared_with, shared_by, access (VIEW or COMMENT only), expires_at, revoked_at, created_at |
| `document_comments` | id, document_id, user_id, body, created_at |
| `approvals` | id, document_id, version_id, requested_by, reviewer_id, status (PENDING, APPROVED or REJECTED; a comment is required when REJECTED), comment, requested_at, decided_at |
| `legal_holds` | id, document_id, reason, placed_by, placed_at, released_by, released_at (only one active hold, `released_at is null`, per document) |
| `notifications` | id, user_id, type, message, document_id, read_at, created_at |
| `password_reset_tokens` | id, user_id, token_hash (unique), expires_at, used_at, created_at |
| `audit_log` | id (bigint), occurred_at, user_id, user_email, action, entity_type, entity_id (uuid), case_id (uuid), details (jsonb), ip_address (inet), prev_hash, row_hash |

Database rules that already exist (the app must work with them, not duplicate them):
- **`audit_log` is append-only.** A trigger fills `prev_hash`, `row_hash` and `id` and blocks UPDATE, DELETE and TRUNCATE. The function `public.verify_audit_chain()` returns `(is_valid, first_broken_id)`.
- **`document_versions` content is immutable.** Only `signature`, `signed_by` and `signed_at` may be updated. Rows cannot be deleted.
- Cases and documents cannot be deleted while they have dependent records (foreign keys restrict). The app should not offer delete for cases, documents or versions.

Hibernate mapping notes:
- Map Postgres enums with `@Enumerated(EnumType.STRING)` plus `@JdbcTypeCode(SqlTypes.NAMED_ENUM)`.
- Arrays (`text[]`, `document_type[]`): `@JdbcTypeCode(SqlTypes.ARRAY)`.
- `jsonb`: `@JdbcTypeCode(SqlTypes.JSON)`. `inet`: map as `String` with a native cast on insert, or use `@JdbcTypeCode(SqlTypes.INET)`.
- Do not write `search_vector`; exclude it from the entity, or map it with `insertable=false, updatable=false`. Run full-text search with a native query.
- **Do not use a JPA entity to write `audit_log`.** Insert with `JdbcTemplate` and leave out `id`, `prev_hash` and `row_hash`: `insert into audit_log (user_id, user_email, action, entity_type, entity_id, case_id, details, ip_address) values (?,?,?,?,?,?,?::jsonb,?::inet)`. An entity for reading audit rows is fine.

## Features to build

### 1. Authentication and authorization
- Login `POST /api/auth/login` (email or badge ID plus password). BCrypt for passwords. Reject DISABLED and INVITED users. Count failed logins; lock the account for 15 minutes after 5 failures.
- Stateless JWT (HS256, `app.jwt.secret`). Claims: user id, role. Filter validates the token on every request.
- `GET /api/auth/me`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`. The reset token is random, only its SHA-256 hash is stored, it expires in 30 minutes and is single-use. Do not reveal whether an email exists. For now, log the reset link to the console (email sending comes later).
- Change password and store/update the user's `signing_public_key` and `key_fingerprint` (`PUT /api/users/me`, `PUT /api/users/me/signing-key`).
- **First admin bootstrap:** on startup, if there are no users and `app.bootstrap.admin-email` and `app.bootstrap.admin-password` are set, create an ACTIVE ADMIN user. Do nothing otherwise.
- Method security with `@PreAuthorize`. Return JSON errors: 401 for not signed in, 403 for no permission (and write an audit entry for denied access to a case or document).
- CORS from `app.cors.allowed-origins`. Security headers on. CSRF off (stateless JWT).

### 2. Roles and access rules (defaults, keep them in one `AccessPolicy` class)
- **ADMIN:** manages users, departments and retention policies; can see all cases.
- **AUDITOR:** read-only access to cases, documents (metadata and files), audit log and reports; no changes.
- **Case access:** a user can open a case if they are the lead officer, a row in `case_members` exists, or they are ADMIN or AUDITOR.
- **Case member access levels:** VIEW (read), COMMENT (read plus comments), UPLOAD (plus new documents and versions), EDIT (plus edit metadata, manage team, request approvals).
- **Classification gate:** PUBLIC documents need case access. CONFIDENTIAL needs case access. SECRET needs lead officer, ADMIN, AUDITOR, or EDIT-level membership.
- **Approvals:** only PROSECUTOR, COURT_CLERK or ADMIN can approve or reject.
- **Shares:** a user can read a document through an active share (not revoked, not expired) even without case access.
- Put these rules in `AccessPolicy` only, with unit tests, so they are easy to change.

### 3. REST API contract (prefix `/api`, JSON, DTOs only, no entities in responses)

This is the exact contract the React frontend is built against. Do not rename paths or fields without telling me.

**Conventions**
- IDs are UUID strings, enums are UPPER_CASE strings, dates are ISO-8601 UTC (`2026-12-15T10:30:00Z`).
- Paging: query `page` (0-based) and `size` (default 20, max 100), plus optional `sort=field,asc|desc`. Paged response: `{ "content": [...], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }`.
- Errors: `{ "timestamp", "status", "error", "message", "path", "fieldErrors": [{ "field", "message" }] }` (`fieldErrors` only for 400 validation errors). Use 400, 401, 403, 404, 409 (conflict, for example duplicate case number) and 413 (file too large).
- `204 No Content` for actions with no result. `201` with the created resource for creates.

| Area | Method and path | Notes |
|---|---|---|
| **Auth** | `POST /auth/login` | body `{identifier, password}` (email or badge ID) returns `{token, expiresAt, user}` |
| | `GET /auth/me` | current user: id, fullName, email, role, department, status, twoFactorEnabled, keyFingerprint |
| | `POST /auth/forgot-password` | `{email}`, always 204 |
| | `POST /auth/reset-password` | `{token, newPassword}`, 204. Also used to set a password from an invite link. |
| **Profile** | `PUT /users/me` | `{fullName}` |
| | `PUT /users/me/password` | `{currentPassword, newPassword}` |
| | `PUT /users/me/signing-key` | `{publicKeyPem}`; the server computes and stores the fingerprint |
| **Users** (ADMIN) | `GET /users?q=&role=&status=&page=` | paged |
| | `POST /users/invite` | `{email, fullName, role, departmentId, badgeId}`; creates an INVITED user and sends a set-password link |
| | `PATCH /users/{id}` | `{role, status, departmentId}` |
| | `GET /users/lookup?q=&role=` | any signed-in user; returns only `{id, fullName, role}` for pickers (lead officer, share, reviewer) |
| | `GET /departments`, `POST /departments` | create is ADMIN only |
| **Cases** | `GET /cases?q=&status=&page=` | only cases the caller can access |
| | `POST /cases` | `{caseNumber, title, description, classification, leadOfficerId}`; 409 if the case number exists |
| | `GET /cases/{id}` | includes the caller's access level, member count, document count |
| | `PATCH /cases/{id}` | `{title, description, classification, status, leadOfficerId}` |
| | `GET /cases/{id}/members` | |
| | `PUT /cases/{id}/members/{userId}` | `{access}`; adds or changes a member |
| | `DELETE /cases/{id}/members/{userId}` | |
| | `GET /cases/{id}/documents?page=` | |
| **Documents** | `POST /documents` | `multipart/form-data`: part `metadata` (JSON `{caseId, docType, title, classification, tags[], retentionPolicyId}`) and part `file`. Creates the document and version 1. |
| | `POST /documents/{id}/versions` | multipart part `file`; creates the next version |
| | `GET /documents/{id}` | metadata, current version, approval status, active legal hold, caller's permissions |
| | `PATCH /documents/{id}` | `{title, docType, classification, tags}` |
| | `GET /documents/{id}/versions` | version number, file name, size, sha256, signature info, uploader, date |
| | `GET /documents/{id}/versions/{versionId}/download` | streams the file; `Content-Disposition` attachment |
| | `POST /documents/{id}/versions/{versionId}/verify` | `{valid, expectedSha256, actualSha256, checkedAt}` |
| | `POST /documents/{id}/versions/{versionId}/signature` | `{signatureBase64, algorithm}`; server verifies it before saving |
| | `GET /documents/{id}/chain-of-custody` | JSON timeline built from the audit log |
| | `GET, POST /documents/{id}/comments` | |
| **Shares** | `POST /documents/{id}/shares` | `{userId, access, expiresAt}` |
| | `GET /documents/{id}/shares` | |
| | `DELETE /documents/{id}/shares/{shareId}` | revoke (sets `revoked_at`) |
| | `GET /shares/with-me` | documents shared with the caller, with access, sharer, expiry |
| **Approvals** | `POST /documents/{id}/approvals` | `{reviewerId?}`; sets status PENDING |
| | `GET /approvals/pending` | pending items for the caller |
| | `POST /approvals/{id}/approve` | `{comment?}` |
| | `POST /approvals/{id}/reject` | `{comment}` (required) |
| **Legal hold and retention** | `POST /documents/{id}/legal-hold` | `{reason}` |
| | `DELETE /documents/{id}/legal-hold` | release |
| | `GET /legal-holds` | active holds |
| | `GET, POST /retention-policies`, `PUT /retention-policies/{id}` | write is ADMIN only |
| | `PUT /documents/{id}/retention-policy` | `{policyId}` |
| **Search** | `GET /search?q=&caseId=&type=&classification=&from=&to=&page=` | full-text, ranked, access-filtered; each hit includes a highlighted snippet (`ts_headline`) |
| **Audit** (ADMIN, AUDITOR) | `GET /audit?userId=&action=&caseId=&from=&to=&page=` | |
| | `GET /audit/verify` | `{isValid, firstBrokenId}` from `verify_audit_chain()` |
| **Reports** (ADMIN, AUDITOR) | `GET /reports/audit.csv?from=&to=` | CSV download, streamed |
| **Notifications** | `GET /notifications?unread=` | |
| | `POST /notifications/{id}/read`, `POST /notifications/read-all` | |
| **Dashboard** | `GET /dashboard` | `{activeCases, documents, pendingApprovals, integrityStatus, recentDocuments[], recentActivity[]}` for the caller |
| **Health** | `GET /actuator/health` (and liveness, readiness) | public; everything else under `/actuator` requires ADMIN |

Rules for this contract:
- Every list or detail endpoint checks access through `AccessPolicy`. Return 404 (not 403) for a case or document the caller has no right to know about, except where the frontend must show "Access denied" (direct URL to a case the user is not a member of: 403 and an audit entry).
- `documents.approval_status` stays in sync with the approvals flow.
- Notifications are created for: approval requested (to reviewer), approval decided (to requester), document shared with you, share expiring in 24 hours (scheduled job), password reset requested (to the user only).

### 4. Document upload and storage (the most important flow)
- Accept PDF, JPEG, PNG, TXT, DOC and DOCX only. Check the real type with Tika, not only the extension or the client's content type. Max 50 MB (the bucket also enforces it).
- Stream the file: compute **SHA-256** while reading, do not load the whole file into memory.
- Storage path: `{caseId}/{documentId}/v{versionNo}/{sanitizedFileName}`. Sanitize file names (no path separators, no control characters).
- Upload to the private Supabase bucket through its REST API using `RestClient` and the secret key (`supabase.secret-key`, `Authorization: Bearer` and `apikey` headers). Wrap this in a `StorageService` interface (upload, download, exists) so it can be mocked in tests.
- In one database transaction: create the `documents` row (if new) and the `document_versions` row, set `current_version_id`. If the database step fails after the file was uploaded, delete the uploaded object so no orphan remains. If the upload fails, write nothing to the database.
- Write an audit entry for every upload, download, share, signature, approval decision, legal hold, login success and failure, and access denial. `details` should hold relevant ids and the file hash, never file content or secrets.

### 5. Quality
- Global exception handler with a consistent error JSON (`timestamp`, `status`, `error`, `message`, `path`). No stack traces or SQL in responses.
- Bean Validation on all request DTOs. Pagination everywhere lists can grow.
- Swagger UI at `/swagger-ui.html` with JWT bearer auth configured, restricted to ADMIN or disabled when `app.swagger.enabled=false`.
- Actuator: expose `health` (with liveness and readiness probes), `info` and `prometheus`; secure everything except `health`.
- Tests: unit tests for `AccessPolicy`, the SHA-256 and storage-path logic, JWT creation/validation and signature verification. Add controller or integration tests for login and a case-access check (a Testcontainers Postgres is optional; mock `StorageService`).
- Write a `README.md` with how to set the environment variables, run with `.\mvnw spring-boot:run`, create the first admin, and call the API from Swagger.

### 6. Email and rate limiting
- Use `spring-boot-starter-mail`. Config: `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`, `app.frontend-url` (for links in emails). Templates (plain text and simple HTML) for: invite / set password, password reset. In the `dev` profile, log the link instead of sending.
- Rate-limit `POST /auth/login`, `/auth/forgot-password` and `/auth/reset-password` per IP and per identifier (for example Bucket4j, or a small in-memory limiter behind an interface so it can move to Redis later). Return 429 with a `Retry-After` header.
- Limit upload and request sizes (`spring.servlet.multipart.max-file-size=50MB`, matching `max-request-size`).
- Add a request correlation ID (header `X-Request-Id`) to logs and error responses. Log in a structured way, without personal data or secrets.

### 7. Deployment (Docker, Kubernetes, Jenkins)
- **Dockerfile:** multi-stage (build with the Maven wrapper on a JDK 21 image, run on `eclipse-temurin:21-jre-alpine`), non-root user, `EXPOSE 8080`, `ENTRYPOINT ["java","-jar","/app/app.jar"]`, container-aware JVM options. Add a `.dockerignore`.
- **`k8s/` manifests** for a namespace `webapps`: Deployment (2 replicas, rolling update, readiness probe `/actuator/health/readiness`, liveness probe `/actuator/health/liveness`, resource requests and limits, non-root, read-only root filesystem where possible), Service (ClusterIP), ConfigMap for non-secret settings, and a **Secret template with empty placeholders** (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SUPABASE_SECRET_KEY`, `JWT_SECRET`, `SMTP_*`). Never commit real values. Add an optional HorizontalPodAutoscaler and Prometheus scrape annotations for `/actuator/prometheus`.
- **`Jenkinsfile`** (declarative) with stages: checkout, `./mvnw clean verify`, SonarQube analysis, Trivy scan of the image, Docker build and push (credentials from Jenkins, not in the file), `kubectl apply` to the EKS cluster, Slack notification on success and failure. Follow the existing Jenkins and EKS setup, and use least-privilege credentials.
- Document in the README how the container reaches Supabase (outbound internet from the cluster) and which environment variables the pod needs.
- Custom metrics: counters for logins (success and failure), uploads, integrity failures and access denials.

## Order of work

1. **Dependencies and configuration:** add missing dependencies, `application.properties` (with `dev` and `prod` profiles), `.env.example`, `.gitignore`. The app must start against the database with no schema errors.
2. **Entities and repositories** for all 14 tables, with the enum, array, jsonb and inet mappings above. `ddl-auto=validate` must pass.
3. **Security foundation:** JWT, login, `/auth/me`, password reset, admin bootstrap, `AccessPolicy`, audit service (JdbcTemplate), global error handling, the error and paging conventions.
4. **Users, departments, profile, cases and members.**
5. **Storage service and the document flow:** upload, versions, download, integrity verification, signing.
6. **Shares, comments, approvals, legal holds, retention policies, notifications.**
7. **Search, audit endpoints, dashboard, reports, chain of custody.**
8. **Email, rate limiting, scheduled jobs (share-expiry notices).**
9. **Tests, Swagger and README.**
10. **Docker, Kubernetes manifests, Jenkinsfile.**

After each step: run `.\mvnw clean verify`, fix errors, and give me a short summary of what changed and what to test, including a list of the contract endpoints now working. Stop and ask me if something in this prompt conflicts with the Boot 4 APIs or the database, rather than guessing silently.

## Rules

- Do not modify the database schema. If you think a table, column or index is missing, list the exact change you recommend and wait.
- Do not put secrets in code, logs, tests or the README.
- Never offer endpoints that edit or delete `audit_log` rows or the content of `document_versions`.
- Keep code in clear packages: `config`, `security`, `domain` (entities), `repository`, `service`, `web` (controllers and DTOs), `storage`, `audit`.
- Prefer constructor injection, records for DTOs, and small focused classes.

## Done when

- The app starts with `.\mvnw spring-boot:run` and connects to Supabase with `ddl-auto=validate`.
- I can log in as the bootstrap admin, create a user and a case, upload a PDF, see its SHA-256, download it, verify its integrity, and see every step in the audit log.
- `GET /api/audit/verify` reports `is_valid = true`.
- A user without access to a case receives 403 and the denial appears in the audit log.
- `.\mvnw clean verify` passes.
- Every endpoint in the API contract exists and behaves as described, so the React frontend works against it without changes.
- The Docker image builds and runs, the `k8s/` manifests apply cleanly to a test namespace, and the Jenkinsfile runs end to end.
