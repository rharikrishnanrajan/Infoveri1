import { apiClient } from './client';

export const documentsApi = {
  async upload({ metadata, file, onUploadProgress }) {
    const formData = new FormData();
    formData.append(
      'metadata',
      new Blob([JSON.stringify(metadata)], { type: 'application/json' })
    );
    formData.append('file', file);
    const { data } = await apiClient.post('/documents', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress,
    });
    return data;
  },

  async uploadVersion(documentId, file, onUploadProgress) {
    const formData = new FormData();
    formData.append('file', file);
    const { data } = await apiClient.post(`/documents/${documentId}/versions`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress,
    });
    return data;
  },

  async get(documentId) {
    const { data } = await apiClient.get(`/documents/${documentId}`);
    return data;
  },

  async update(documentId, payload) {
    const { data } = await apiClient.patch(`/documents/${documentId}`, payload);
    return data;
  },

  async listVersions(documentId, { page = 0, size = 20 } = {}) {
    const { data } = await apiClient.get(`/documents/${documentId}/versions`, {
      params: { page, size },
    });
    return data;
  },

  async downloadVersion(documentId, versionId) {
    const response = await apiClient.get(
      `/documents/${documentId}/versions/${versionId}/download`,
      { responseType: 'blob' }
    );
    return response;
  },

  async verifyVersion(documentId, versionId) {
    const { data } = await apiClient.post(
      `/documents/${documentId}/versions/${versionId}/verify`
    );
    return data;
  },

  async signVersion(documentId, versionId, { signatureBase64, algorithm = 'SHA256withRSA' }) {
    const { data } = await apiClient.post(
      `/documents/${documentId}/versions/${versionId}/signature`,
      { signatureBase64, algorithm }
    );
    return data;
  },

  async chainOfCustody(documentId) {
    const { data } = await apiClient.get(`/documents/${documentId}/chain-of-custody`);
    return data;
  },

  async listComments(documentId, { page = 0, size = 50 } = {}) {
    const { data } = await apiClient.get(`/documents/${documentId}/comments`, {
      params: { page, size },
    });
    return data;
  },

  async addComment(documentId, body) {
    const { data } = await apiClient.post(`/documents/${documentId}/comments`, { body });
    return data;
  },
};
