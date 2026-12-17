# Prompt: Build the Infoveri frontend (React)

Paste everything below into your AI coding tool (Claude Code, Cursor, Copilot Chat or similar). Before you do:

1. Create a new React project folder (for example `D:\infoveri-frontend`) and open it in the tool.
2. Put the reference images in `docs/reference/` inside the project (rename it in the prompt below if yours is different).
3. Copy `DESIGN.md` into the project root.
4. Fill in the list under "Reference folder contents" with the file names in your folder. If you skip this, the tool is told to list the folder itself and match the images to screens.

---

## Role and goal

You are a senior frontend engineer and UI implementer. Build the **entire frontend of Infoveri**, a secure document management web app for legal and investigation documents (cases, evidence documents, versions, approvals, audit trail), as a React application. It must match the reference images in `docs/reference/` as closely as possible on desktop and mobile, and work against the Infoveri Spring Boot backend API.

## Sources of truth

1. **`docs/reference/` images:** the visual source of truth for layout, spacing, hierarchy, content and mobile behavior. Open and study every image before writing code.
2. **`DESIGN.md`:** the design tokens and rules (colors, typography, spacing, radii, components, accessibility, motion). Use it for exact values.
3. If an image and `DESIGN.md` disagree on a layout detail, follow the **image**. If they disagree on a token value (a color hex, font size), follow **`DESIGN.md`** and tell me about the difference.
4. If a screen has no reference image, build it from `DESIGN.md` using the closest existing screen as a pattern, and list it in your report as "built without a reference".
5. Sample values in the images (names in `[brackets]`, counts, case titles, hashes) are placeholders. In the app, all data comes from the API.

### Reference folder contents (fill in, or let the tool discover)

```
docs/reference/
  <list the file names here, for example:
   Desktop - Dashboard.png, Mobile - Dashboard.png, Desktop - Login.png ...>
```

**Step 0 (before any code):** list the folder, open each image, and give me a table: image file, screen it shows, desktop or mobile. Flag images you cannot match to a screen and screens that have no image. Wait for my OK only if more than three images are unmatched; otherwise continue.

## Tech stack (fixed)

- **React** (current stable) with **Vite**, **JavaScript (JSX)**. No TypeScript unless I ask.
- **React Router** for routing, **TanStack Query** for server data, **axios** for HTTP, **React Hook Form** for forms (with **Zod** for validation).
- **Tailwind CSS** with a theme built from the tokens in `DESIGN.md`. No component library that imposes its own look. Small headless helpers are fine (for example Radix primitives for dialog, dropdown and tabs).
- **lucide-react** for icons, **Inter** for text (self-hosted or from the font package, not a CDN at runtime).
- Tests: **Vitest** and **React Testing Library**. Mock the API in dev and tests with **MSW** only until the backend is reachable, and keep the mocks in a separate `mocks/` folder that is not loaded in production builds.
- **Never** install or use the Supabase client in the frontend. The browser talks only to the backend API.
- Check library versions are current and compatible before installing.

## Configuration

- `VITE_API_BASE_URL` (for example `http://localhost:8080/api`). Provide `.env.example`; keep real `.env` files out of Git.
- The backend allows CORS from `http://localhost:5173`, so run the dev server on port 5173.
- No secrets in the frontend, ever.

## Application structure

```
src/
  app/            router, providers, layouts, route guards
  api/            axios instance, one module per resource (auth, cases, documents, ...)
  components/     shared UI: Button, Input, Select, Textarea, Checkbox, Card, Tag, StatusPill,
                  DataRow/Table, Tabs, Modal, ConfirmDialog, Toast, EmptyState, Skeleton,
                  FileDropzone, HashText, Sidebar, TopBar, BottomNav, PageHeader
  features/       auth, dashboard, cases, documents, search, approvals, shares, audit,
                  reports, retention, users, profile, notifications
  hooks/          useAuth, usePermissions, useDebounce, useMediaQuery
  lib/            formatters (date, size, hash shortening), constants, permission rules
  styles/         tailwind and tokens
  mocks/          MSW handlers (dev and tests only)
```

## Layout and responsiveness

- **Desktop (768 px and up):** sidebar (248 px) plus a top bar (breadcrumb and notification bell) plus a content area, as in the references.
- **Mobile (below 768 px):** top bar with logo and bell, and a bottom navigation (Dashboard, Cases, Documents, Search, Audit) plus a **More** sheet for everything else (Approvals, Shared with me, Reports, Retention, Users and roles, Profile, Log out). Tables become stacked label-and-value rows, panels stack to a single column, buttons stay at least 44 px high, inputs are full width.
- Match the mobile reference images for each screen. Test at 390 px, 768 px and 1440 px.
- **Sidebar items:** the design only shows six items, but the app needs more. Show these, in this order, with role-based visibility: Dashboard, Cases, Documents (with Approvals and Shared with me as sub-items), Search, Audit log, Reports, Retention, Users and roles (ADMIN only), then the user block with Profile and Log out at the bottom. Audit log and Reports are for ADMIN and AUDITOR only.

## Screens, routes and API (build all 18)

The backend is a Spring Boot REST API under `/api`, JSON, JWT bearer auth. Endpoint names below are the intended contract; if the real backend differs, adapt in `src/api/` only and tell me.

| # | Screen | Route | Main API calls |
|---|---|---|---|
| 1 | Loading (app start, logo, progress) | shown while the session check runs | `GET /auth/me` |
| 2 | Login | `/login` | `POST /auth/login` |
| 3 | Reset password (request, and set new password from the emailed link) | `/forgot-password`, `/reset-password?token=` | `POST /auth/forgot-password`, `POST /auth/reset-password` |
| 4 | Dashboard | `/` | `GET /dashboard` (counts, recent documents, recent activity) |
| 5 | Cases list | `/cases` | `GET /cases?status=&q=&page=` |
| 6 | Create case | `/cases/new` | `POST /cases`, `GET /users` (lead officer choices) |
| 7 | Case details (documents, team, chain of custody) | `/cases/:id` | `GET /cases/{id}`, `GET /cases/{id}/documents`, members endpoints |
| 8 | Upload document | `/documents/upload` (and `?caseId=`) | `POST /documents` (multipart), sign step via the signature endpoint |
| 9 | Document details (preview, versions, integrity, share, approval) | `/documents/:id` | `GET /documents/{id}`, versions, download, verify, shares, approvals |
| 10 | Search | `/search?q=` | `GET /search?q=&caseId=&type=&classification=&from=&to=` |
| 11 | Approvals | `/approvals` | `GET /approvals/pending`, approve and reject endpoints |
| 12 | Shared with me | `/shared` | `GET /shares/with-me` |
| 13 | Audit log | `/audit` | `GET /audit`, `GET /audit/verify` |
| 14 | Reports | `/reports` | audit report CSV, chain-of-custody export |
| 15 | Retention and legal hold | `/retention` | retention policy endpoints, legal hold place and release |
| 16 | Users and roles | `/admin/users` | `GET /users`, invite, update role and status |
| 17 | Profile and security | `/profile` | `GET /auth/me`, `PUT /users/me`, `PUT /users/me/signing-key`, change password |
| 18 | Error pages | `/403`, `*` (404) | none |

Also build: the **notification panel** opened from the bell (list, mark as read), toasts, confirmation dialogs (for example reject, release hold, revoke share), empty states and skeleton loaders. The reference images do not include these, so base them on `DESIGN.md` and the existing components, and keep them consistent.

## Behavior rules

- **Auth:** after login, keep the JWT in memory and mirror it in `sessionStorage` so a page refresh keeps the session; never `localStorage`. Attach it with an axios interceptor. On 401, clear the session and go to `/login` with a return path. On 403, show the Access denied page.
- **Route guards and permissions:** a `ProtectedRoute` and a `usePermissions` hook decide what each role (ADMIN, INVESTIGATING_OFFICER, PROSECUTOR, COURT_CLERK, FORENSIC_ANALYST, AUDITOR) sees. Hide actions a role cannot use, but never rely on this for security; the server enforces access.
- **Roles:** only PROSECUTOR, COURT_CLERK and ADMIN see Approve and Reject. Case member levels (VIEW, COMMENT, UPLOAD, EDIT) decide who sees upload, edit and team management buttons. Users and roles is ADMIN only.
- **Classification tags:** Secret, Confidential, Public, with the colors and dot from `DESIGN.md`. Status pills for Verified, Signed, Pending, Active and Expiring soon.
- **Hashes** are shown shortened (`a3f9…c21e`) in monospace, with a "copy full hash" action.
- **Upload:** drag and drop plus file picker, client-side check of type (PDF, JPEG, PNG, TXT, DOC, DOCX) and size (max 50 MB), upload progress, clear success and error messages. The optional "sign with my key" step uses the Web Crypto API to sign the SHA-256 hash with the user's private key, which is **never sent to the server and never stored by the app** (the user supplies it from a file). If this is too large for a first version, build the UI and leave a clearly marked TODO, and tell me.
- **Download and preview:** go through the backend endpoint with the JWT (fetch as a blob). Show a PDF or image preview where possible.
- **Tables:** server-side pagination and sorting, debounced filters, URL query parameters for filters so pages can be shared and refreshed.
- **Forms:** inline validation messages tied to fields, disabled submit while saving, and no loss of input on a server error.
- **Dates:** display in the user's locale and time zone. File sizes and counts formatted readably.
- Every API call has loading, empty and error states.

## Accessibility and quality

- Meet the rules in `DESIGN.md`: visible labels on every input, visible keyboard focus (cyan outline), color is never the only signal, contrast as specified, `aria-label` on icon-only buttons, modals trap focus and close with Escape, the loading status uses `role="status"`.
- Respect `prefers-reduced-motion`.
- No console errors or warnings. No unused code.
- Lighthouse accessibility score 90 or higher on the main screens.
- Tests for: login flow, route guard and role visibility, the upload form validation, the table filters, and the formatters. Aim for meaningful tests, not a coverage number.

## Deployment

- Multi-stage **Dockerfile** (Node build, then Nginx serving the static build) with an Nginx config that supports client-side routing (fallback to `index.html`), gzip, and security headers.
- The API base URL is set at build time through `VITE_API_BASE_URL`.
- Add a `Jenkinsfile` stage snippet (install, lint, test, build, docker build) that I can merge into my existing pipeline.
- `README.md`: how to install, run, test, build, set environment variables, and the project structure.

## Order of work

1. **Step 0:** the reference inventory table described above.
2. **Foundation:** Vite project, Tailwind theme from `DESIGN.md`, fonts, router, providers, the axios client, auth context.
3. **Shared components** (listed under "Application structure") with a simple internal preview page at `/dev/components` (development only) to compare them with the references.
4. **Layouts:** desktop shell, mobile shell, auth layout, loading screen.
5. **Auth screens:** Login, Reset password, Error pages, Profile and security.
6. **Core screens:** Dashboard, Cases list, Create case, Case details.
7. **Documents:** Upload, Document details, Search, Shared with me, Approvals.
8. **Governance:** Audit log, Reports, Retention and legal hold, Users and roles.
9. **Notifications panel, toasts, dialogs, empty and loading states.**
10. **Tests, accessibility pass, Docker and Jenkins files, README.**

After each step: run lint, tests and `npm run build`, compare the result with the reference image at both desktop and mobile widths, fix differences, and give me a short summary of what you built, what differs from the reference and why, and what to check by hand. Stop and ask me if the backend contract does not match this prompt, rather than guessing silently.

## Rules

- Do not copy placeholder text or sample numbers from the images into the app.
- Do not use inline styles or one-off colors; use the theme tokens. If a color or spacing value is missing, add it to the theme and tell me.
- Do not invent features or screens that are not listed here.
- Do not store secrets or tokens in `localStorage`, code, or logs.
- Keep components small, named clearly, and reused wherever the references repeat a pattern (cards, rows, tags, pills, buttons).

## Done when

- All 18 screens exist and match the reference images at desktop (1440 px) and mobile (390 px), apart from differences you have listed.
- I can log in, see the dashboard, create a case, upload a document, see its hash, search for it, request and decide an approval, share it, and see every action in the audit log, using the real backend.
- Role-based visibility works for each role.
- `npm run lint`, `npm test` and `npm run build` pass, and the Docker image builds and serves the app.
