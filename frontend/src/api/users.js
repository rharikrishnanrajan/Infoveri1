import { apiClient } from './client';

export const usersApi = {
  async list({ q = '', role = '', status = '', page = 0, size = 20 } = {}) {
    const params = { page, size };
    if (q) params.q = q;
    if (role) params.role = role;
    if (status) params.status = status;
    const { data } = await apiClient.get('/users', { params });
    return data;
  },

  async lookup({ q = '', role = '' } = {}) {
    const params = {};
    if (q) params.q = q;
    if (role) params.role = role;
    const { data } = await apiClient.get('/users/lookup', { params });
    return data;
  },

  async invite(payload) {
    const { data } = await apiClient.post('/users/invite', payload);
    return data;
  },

  async update(userId, payload) {
    const { data } = await apiClient.patch(`/users/${userId}`, payload);
    return data;
  },

  async updateProfile(payload) {
    const { data } = await apiClient.put('/users/me', payload);
    return data;
  },

  async changePassword(payload) {
    await apiClient.put('/users/me/password', payload);
  },

  async updateSigningKey(publicKeyPem) {
    const { data } = await apiClient.put('/users/me/signing-key', { publicKeyPem });
    return data;
  },

  async listDepartments() {
    const { data } = await apiClient.get('/departments');
    return data;
  },

  async createDepartment(name) {
    const { data } = await apiClient.post('/departments', { name });
    return data;
  },
};
