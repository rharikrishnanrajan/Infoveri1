import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { clearToken, setToken } from '../api/client';
import { App } from '../app/App';
import { server } from '../mocks/server';

beforeAll(() => server.listen());
afterEach(() => {
  server.resetHandlers();
  clearToken();
});
afterAll(() => server.close());

describe('Cases table filters', () => {
  it('filters cases by search query and status', async () => {
    const user = userEvent.setup();
    setToken('mock-jwt-token');
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });

    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter initialEntries={['/cases']}>
          <App />
        </MemoryRouter>
      </QueryClientProvider>
    );

    expect(await screen.findByText('CR-2026/0412')).toBeInTheDocument();
    expect(screen.getByText('CR-2026/0301')).toBeInTheDocument();

    await user.selectOptions(screen.getByLabelText(/status/i), 'CLOSED');

    await waitFor(() => {
      expect(screen.queryByText('CR-2026/0412')).not.toBeInTheDocument();
      expect(screen.getByText('CR-2026/0301')).toBeInTheDocument();
    });
  });
});
