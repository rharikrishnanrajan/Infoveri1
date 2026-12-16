# Infoveri Frontend (`frontend/`)

React + Vite frontend for **Infoveri**, a secure document management system for legal and investigation documents.

## Tech Stack
- React 19 + Vite (JSX)
- React Router, TanStack Query, Axios
- React Hook Form + Zod
- Tailwind CSS v4, `@fontsource/inter`, `@fontsource/jetbrains-mono`, `lucide-react`
- Vitest + React Testing Library + MSW

## Setup & Environment Variables
Copy `.env.example` to `.env`:

```powershell
Copy-Item .env.example .env
```

| Variable | Default | Description |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080/api` | Backend REST API base URL |

Never commit `.env` or place secrets in frontend code.

## Scripts
From `frontend/`:

```powershell
npm install
npm run dev       # Starts dev server on http://localhost:5173
npm run lint      # Runs oxlint
npm test          # Runs Vitest suite
npm run build     # Builds production bundle into dist/
```

## Docker
```powershell
docker build --build-arg VITE_API_BASE_URL=http://localhost:8080/api -t infoveri-frontend:latest .
docker run --rm -p 8081:80 infoveri-frontend:latest
```

## Project Structure
```
src/
  app/          App router, AuthProvider, ToastProvider, AppLayout, ProtectedRoute
  api/          Axios client + auth, users, cases, documents, collaboration, audit modules
  components/   Shared UI primitives (Button, Input, Select, DataTable, Modal, Sidebar, etc.)
  features/     18 screens organized by domain + dev component preview
  hooks/        useAuth, usePermissions, useDebounce, useMediaQuery
  lib/          constants, formatters, permission helpers
  mocks/        MSW handlers for tests (never loaded in production)
  styles/       Tailwind v4 theme tokens and responsive table/dialog rules
  test/         Vitest + React Testing Library suites
```
