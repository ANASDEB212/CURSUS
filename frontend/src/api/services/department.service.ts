import api from '../axios.config'
import type { Department, CreateDepartmentRequest, DepartmentSummary } from '@/types/department.types'

export const departmentService = {
  getAll: () =>
    api.get<Department[]>('/departments').then((r) => r.data),

  getById: (id: number) =>
    api.get<Department>(`/departments/${id}`).then((r) => r.data),

  getMyDepartment: () =>
    api.get<Department>('/departments/my').then((r) => r.data),

  create: (data: CreateDepartmentRequest) =>
    api.post<Department>('/departments', data).then((r) => r.data),

  update: (id: number, data: Partial<CreateDepartmentRequest>) =>
    api.put<Department>(`/departments/${id}`, data).then((r) => r.data),

  getSummary: (id: number) =>
    api.get<DepartmentSummary>(`/departments/${id}/summary`).then((r) => r.data),

  removeHeadTeacher: (id: number) =>
    api.delete<Department>(`/departments/${id}/head-teacher`).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/departments/${id}`).then((r) => r.data),
}
