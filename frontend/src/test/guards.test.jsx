import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { MemoryRouter } from 'react-router-dom';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { clearToken, setToken } from '../api/client';
import { App } from '../app/App';
import { mockUser } from '../mocks/handlers';
import { server } from '../mocks/server';

beforeAll(() => server.listen());
afterEach(() => {
  server.resetHandlers();
  clearToken();
});
afterAll(() => server.close());

function renderApp(initialEntry) {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Route guards & role visibility', () => {
  it('redirects unauthenticated users to /login', async () => {
    renderApp('/cases');
    expect(await screen.findByRole('heading', { name: /sign in/i })).toBeInTheDocument();
  });

  it('redirects non-ADMIN away from /admin/users to /403 and hides admin nav', async () => {
    setToken('mock-jwt-token');
    renderApp('/admin/users');

    expect(await screen.findByText('403')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /users and roles/i })).not.toBeInTheDocument();
  });

  it('shows Audit log and Users and roles for ADMIN', async () => {
    server.use(
      http.get('http://localhost:8080/api/auth/me', () =>
        HttpResponse.json(
          { ...mockUser, role: 'ADMIN' },
          { headers: { 'Access-Control-Allow-Origin': '*' } }
        )
      )
    );
    setToken('mock-jwt-token');
    renderApp('/');

    await waitFor(() => {
      expect(screen.getByRole('link', { name: /audit log/i })).toBeInTheDocument();
      expect(screen.getByRole('link', { name: /users and roles/i })).toBeInTheDocument();
    });
  });
});
