import api from '../axios.config'
import type { Semester, CreateSemesterRequest, SemesterSummary } from '@/types/semester.types'

export const semesterService = {
  getAll: () =>
    api.get<Semester[]>('/semesters').then((r) => r.data),

  getByDepartment: (departmentId: number) =>
    api.get<Semester[]>(`/semesters/department/${departmentId}`).then((r) => r.data),

  getSummary: (id: number) =>
    api.get<SemesterSummary>(`/semesters/${id}/summary`).then((r) => r.data),

  create: (data: CreateSemesterRequest) =>
    api.post<Semester>('/semesters', data).then((r) => r.data),

  update: (id: number, data: Partial<CreateSemesterRequest>) =>
    api.put<Semester>(`/semesters/${id}`, data).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/semesters/${id}`).then((r) => r.data),
}
