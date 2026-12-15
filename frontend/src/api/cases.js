import { apiClient } from './client';

export const casesApi = {
  async list({ q = '', status = '', page = 0, size = 20 } = {}) {
    const params = { page, size };
    if (q) params.q = q;
    if (status) params.status = status;
    const { data } = await apiClient.get('/cases', { params });
    return data;
  },

  async get(caseId) {
    const { data } = await apiClient.get(`/cases/${caseId}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/cases', payload);
    return data;
  },

  async update(caseId, payload) {
    const { data } = await apiClient.patch(`/cases/${caseId}`, payload);
    return data;
  },

  async listMembers(caseId, { page = 0, size = 50 } = {}) {
    const { data } = await apiClient.get(`/cases/${caseId}/members`, { params: { page, size } });
    return data;
  },

  async upsertMember(caseId, userId, access) {
    const { data } = await apiClient.put(`/cases/${caseId}/members/${userId}`, { access });
    return data;
  },

  async removeMember(caseId, userId) {
    await apiClient.delete(`/cases/${caseId}/members/${userId}`);
  },

  async listDocuments(caseId, { page = 0, size = 20 } = {}) {
    const { data } = await apiClient.get(`/cases/${caseId}/documents`, { params: { page, size } });
    return data;
  },
};
