import api from '../axios.config'
import type { Deliberation, DeliberationPV } from '@/types/deliberation.types'

export const deliberationService = {
  getAll: () =>
    api.get<Deliberation[]>('/deliberations').then((r) => r.data),

  getBySemester: (semesterId: number) =>
    api.get<Deliberation[]>(`/deliberations/semester/${semesterId}/results`).then((r) => r.data),

  process: (semesterId: number) =>
    api.post(`/deliberations/semester/${semesterId}`).then((r) => r.data),

  validate: (id: number) =>
    api.put<Deliberation>(`/deliberations/${id}/validate`).then((r) => r.data),

  getByStudent: (studentId: number) =>
    api.get<Deliberation[]>(`/deliberations/student/${studentId}`).then((r) => r.data),

  generatePV: (id: number) =>
    api.post<DeliberationPV>(`/deliberations/${id}/generate-pv`).then((r) => r.data),

  getPV: (id: number) =>
    api.get<DeliberationPV>(`/deliberations/${id}/pv`).then((r) => r.data),

  validateAll: (semesterId: number) =>
    api.put(`/deliberations/semester/${semesterId}/validate-all`).then((r) => r.data),

  deleteOne: (id: number) =>
    api.delete(`/deliberations/${id}`).then((r) => r.data),

  deleteAllBySemester: (semesterId: number) =>
    api.delete(`/deliberations/semester/${semesterId}`).then((r) => r.data),
}
