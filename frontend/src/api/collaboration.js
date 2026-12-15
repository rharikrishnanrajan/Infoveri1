import { apiClient } from './client';

export const collaborationApi = {
  // Shares
  async createShare(documentId, { userId, access, expiresAt }) {
    const { data } = await apiClient.post(`/documents/${documentId}/shares`, {
      userId,
      access,
      expiresAt,
    });
    return data;
  },

  async listDocumentShares(documentId) {
    const { data } = await apiClient.get(`/documents/${documentId}/shares`);
    return data;
  },

  async revokeShare(documentId, shareId) {
    await apiClient.delete(`/documents/${documentId}/shares/${shareId}`);
  },

  async sharedWithMe({ page = 0, size = 20 } = {}) {
    const { data } = await apiClient.get('/shares/with-me', { params: { page, size } });
    return data;
  },

  // Approvals
  async requestApproval(documentId, payload = {}) {
    const { data } = await apiClient.post(`/documents/${documentId}/approvals`, payload);
    return data;
  },

  async pendingApprovals({ page = 0, size = 20 } = {}) {
    const { data } = await apiClient.get('/approvals/pending', { params: { page, size } });
    return data;
  },

  async approve(approvalId, comment) {
    const { data } = await apiClient.post(`/approvals/${approvalId}/approve`, {
      comment: comment || null,
    });
    return data;
  },

  async reject(approvalId, comment) {
    const { data } = await apiClient.post(`/approvals/${approvalId}/reject`, { comment });
    return data;
  },

  // Legal holds
  async listLegalHolds() {
    const { data } = await apiClient.get('/legal-holds');
    return data;
  },

  async placeLegalHold(documentId, reason) {
    const { data } = await apiClient.post(`/documents/${documentId}/legal-hold`, { reason });
    return data;
  },

  async releaseLegalHold(documentId) {
    await apiClient.delete(`/documents/${documentId}/legal-hold`);
  },

  // Retention policies
  async listRetentionPolicies() {
    const { data } = await apiClient.get('/retention-policies');
    return data;
  },

  async createRetentionPolicy(payload) {
    const { data } = await apiClient.post('/retention-policies', payload);
    return data;
  },

  async updateRetentionPolicy(policyId, payload) {
    const { data } = await apiClient.put(`/retention-policies/${policyId}`, payload);
    return data;
  },

  async assignRetentionPolicy(documentId, policyId) {
    const { data } = await apiClient.put(`/documents/${documentId}/retention-policy`, {
      policyId,
    });
    return data;
  },

  // Notifications
  async listNotifications({ unread, page = 0, size = 20 } = {}) {
    const params = { page, size };
    if (typeof unread === 'boolean') params.unread = unread;
    const { data } = await apiClient.get('/notifications', { params });
    return data;
  },

  async markNotificationRead(notificationId) {
    const { data } = await apiClient.post(`/notifications/${notificationId}/read`);
    return data;
  },

  async markAllNotificationsRead() {
    const { data } = await apiClient.post('/notifications/read-all');
    return data;
  },
};
