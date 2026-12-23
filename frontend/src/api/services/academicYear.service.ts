import api from '../axios.config'
import type { AcademicYear, AcademicYearSummary } from '@/types/academicYear.types'

export const academicYearService = {
  getAll: () =>
    api.get<AcademicYear[]>('/academic-years').then((r) => r.data),

  create: (data: { label: string; startDate: string; endDate: string }) =>
    api.post<AcademicYear>('/academic-years', data).then((r) => r.data),

  getSummary: (id: number) =>
    api.get<AcademicYearSummary>(`/academic-years/${id}/summary`).then((r) => r.data),

  update: (id: number, data: { label: string; startDate: string; endDate: string }) =>
    api.put<AcademicYear>(`/academic-years/${id}`, data).then((r) => r.data),

  activate: (id: number) =>
    api.put<AcademicYear>(`/academic-years/${id}/activate`).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/academic-years/${id}`),
}
