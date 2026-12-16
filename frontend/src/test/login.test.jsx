import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { clearToken, getToken } from '../api/client';
import { App } from '../app/App';
import { server } from '../mocks/server';

beforeAll(() => server.listen());
afterEach(() => {
  server.resetHandlers();
  clearToken();
});
afterAll(() => server.close());

function renderApp(initialEntry = '/login') {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Login flow', () => {
  it('shows validation errors when submitted empty', async () => {
    const user = userEvent.setup();
    renderApp('/login');

    await user.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText(/email or badge id is required/i)).toBeInTheDocument();
  });

  it('shows server error on invalid credentials', async () => {
    const user = userEvent.setup();
    renderApp('/login');

    await user.type(screen.getByLabelText(/email or badge id/i), 'officer@department.gov.in');
    await user.type(screen.getByLabelText(/password/i), 'wrong');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    expect(await screen.findByText(/invalid credentials/i)).toBeInTheDocument();
    expect(getToken()).toBeNull();
  });

  it('logs in and stores JWT in sessionStorage', async () => {
    const user = userEvent.setup();
    renderApp('/login');

    await user.type(screen.getByLabelText(/email or badge id/i), 'officer@department.gov.in');
    await user.type(screen.getByLabelText(/password/i), 'correct-pass');
    await user.click(screen.getByRole('button', { name: /sign in/i }));

    await waitFor(() => {
      expect(getToken()).toBe('mock-jwt-token');
      expect(screen.getByRole('heading', { name: /dashboard/i })).toBeInTheDocument();
    });
  });
});
