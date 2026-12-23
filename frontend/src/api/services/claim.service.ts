import api from '../axios.config'
import type { Claim, ClaimRequest, ClaimPeriod } from '@/types/claim.types'

export const claimService = {
  // ── Admin ────────────────────────────────────────────────
  getAll: () => api.get<Claim[]>('/claims').then((r) => r.data),

  adminDelete: (id: number) => api.delete(`/claims/admin/${id}`),

  adminDeleteAll: () => api.delete('/claims/admin'),

  // ── Student ──────────────────────────────────────────────
  submit: (data: ClaimRequest) =>
    api.post<Claim>('/claims', data).then((r) => r.data),

  getMy: () => api.get<Claim[]>('/claims/my').then((r) => r.data),

  getById: (id: number) => api.get<Claim>(`/claims/${id}`).then((r) => r.data),

  cancel: (id: number) => api.delete(`/claims/${id}`),

  // ── Teacher ──────────────────────────────────────────────
  getAssigned: () =>
    api.get<Claim[]>('/claims/teacher/assigned').then((r) => r.data),

  teacherReview: (id: number, data: { decision: string; comment?: string; correctedGrade?: number }) =>
    api.put<Claim>(`/claims/${id}/teacher-review`, data).then((r) => r.data),

  getByModule: (moduleId: number) =>
    api.get<Claim[]>(`/claims/module/${moduleId}`).then((r) => r.data),

  // ── Chef de filière ──────────────────────────────────────
  getByDepartment: (deptId: number) =>
    api.get<Claim[]>(`/claims/department/${deptId}`).then((r) => r.data),

  transmit: (id: number) =>
    api.put<Claim>(`/claims/${id}/transmit`).then((r) => r.data),

  // ── Claim Periods ────────────────────────────────────────
  getAllPeriods: () =>
    api.get<ClaimPeriod[]>('/claim-periods').then((r) => r.data),

  getActivePeriods: () =>
    api.get<ClaimPeriod[]>('/claim-periods/active').then((r) => r.data),

  getRetakeClaimStatus: (semesterId: number) =>
    api.get<'NONE' | 'ACTIVE' | 'CLOSED'>(`/claim-periods/semester/${semesterId}/retake-status`).then((r) => r.data),

  createPeriod: (data: {
    semesterId: number
    type: string
    openDate: string
    closeDate: string
  }) => api.post<ClaimPeriod>('/claim-periods', data).then((r) => r.data),

  closePeriod: (id: number) =>
    api.put<ClaimPeriod>(`/claim-periods/${id}/close`).then((r) => r.data),

  extendPeriod: (id: number, data: { openDate: string; closeDate: string }) =>
    api.put<ClaimPeriod>(`/claim-periods/${id}/extend`, data).then((r) => r.data),

  deletePeriod: (id: number) =>
    api.delete(`/claim-periods/${id}`),

  getStats: (semesterId: number) =>
    api.get(`/claims/stats/semester/${semesterId}`).then((r) => r.data),

  getGlobalStats: () =>
    api.get<{ total: number; pending: number; underReview: number; resolved: number }>(
      '/claims/stats/global'
    ).then((r) => r.data),
}
