import { apiClient } from './client';

export const auditApi = {
  async dashboard() {
    const { data } = await apiClient.get('/dashboard');
    return data;
  },

  async search({ q, caseId, type, classification, from, to, page = 0, size = 20 }) {
    const params = { q, page, size };
    if (caseId) params.caseId = caseId;
    if (type) params.type = type;
    if (classification) params.classification = classification;
    if (from) params.from = from;
    if (to) params.to = to;
    const { data } = await apiClient.get('/search', { params });
    return data;
  },

  async listAudit({ userId, user, action, caseId, from, to, page = 0, size = 20 } = {}) {
    const params = { page, size };
    if (userId) params.userId = userId;
    if (user) params.user = user;
    if (action) params.action = action;
    if (caseId) params.caseId = caseId;
    if (from) params.from = from;
    if (to) params.to = to;
    const { data } = await apiClient.get('/audit', { params });
    return data;
  },

  async verifyAuditChain() {
    const { data } = await apiClient.get('/audit/verify');
    return data;
  },

  async downloadAuditCsv({ from, to } = {}) {
    const params = {};
    if (from) params.from = from;
    if (to) params.to = to;
    const response = await apiClient.get('/reports/audit.csv', {
      params,
      responseType: 'blob',
    });
    return response;
  },
};
