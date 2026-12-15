import { apiClient } from './client';

export const authApi = {
  async login({ identifier, password }) {
    const { data } = await apiClient.post('/auth/login', { identifier, password });
    return data;
  },

  async me() {
    const { data } = await apiClient.get('/auth/me');
    return data;
  },

  async forgotPassword({ email }) {
    await apiClient.post('/auth/forgot-password', { email });
  },

  async resetPassword({ token, newPassword }) {
    await apiClient.post('/auth/reset-password', { token, newPassword });
  },
};
