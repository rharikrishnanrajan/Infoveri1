import { http, HttpResponse } from 'msw';

const BASE = 'http://localhost:8080/api';
const CORS_HEADERS = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET,POST,PUT,PATCH,DELETE,OPTIONS',
  'Access-Control-Allow-Headers': 'Authorization,Content-Type',
};

function corsJson(data, status = 200) {
  return HttpResponse.json(data, { status, headers: CORS_HEADERS });
}

export const mockUser = {
  id: '11111111-1111-1111-1111-111111111111',
  email: 'officer@department.gov.in',
  fullName: 'A. Sharma',
  role: 'INVESTIGATING_OFFICER',
  status: 'ACTIVE',
  twoFactorEnabled: false,
  hasSigningKey: true,
  keyFingerprint: '4f9a1234567890c2',
};

export const handlers = [
  http.options(`${BASE}/*`, () => {
    return new HttpResponse(null, { status: 204, headers: CORS_HEADERS });
  }),

  http.post(`${BASE}/auth/login`, async ({ request }) => {
    const body = await request.json();
    if (body.password === 'wrong') {
      return corsJson({ message: 'Invalid credentials' }, 401);
    }
    return corsJson({
      token: 'mock-jwt-token',
      tokenType: 'Bearer',
      expiresAt: '2026-12-16T00:00:00Z',
      user: mockUser,
    });
  }),

  http.get(`${BASE}/auth/me`, () => corsJson(mockUser)),

  http.get(`${BASE}/dashboard`, () =>
    corsJson({
      activeCases: 4,
      documents: 12,
      pendingApprovals: 1,
      unreadNotifications: 0,
      integrityStatus: 'VALID',
      recentDocuments: [],
      recentActivity: [],
    })
  ),

  http.get(`${BASE}/notifications`, () =>
    corsJson({
      content: [],
      page: 0,
      size: 15,
      totalElements: 0,
      totalPages: 0,
    })
  ),

  http.get(`${BASE}/cases`, ({ request }) => {
    const url = new URL(request.url);
    const q = url.searchParams.get('q') || '';
    const status = url.searchParams.get('status') || '';
    const all = [
      {
        id: 'c1',
        caseNumber: 'CR-2026/0412',
        title: 'Warehouse theft',
        leadOfficerName: 'A. Sharma',
        status: 'UNDER_INVESTIGATION',
        classification: 'CONFIDENTIAL',
      },
      {
        id: 'c2',
        caseNumber: 'CR-2026/0301',
        title: 'Closed archive',
        leadOfficerName: 'B. Verma',
        status: 'CLOSED',
        classification: 'PUBLIC',
      },
    ];
    const filtered = all.filter((c) => {
      if (status && c.status !== status) return false;
      if (q && !`${c.caseNumber} ${c.title}`.toLowerCase().includes(q.toLowerCase())) return false;
      return true;
    });
    return corsJson({
      content: filtered,
      page: 0,
      size: 20,
      totalElements: filtered.length,
      totalPages: 1,
    });
  }),
];
