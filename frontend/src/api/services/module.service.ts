import api from '../axios.config'
import type { Module, CreateModuleRequest } from '@/types/module.types'

export const moduleService = {
  getAll: () =>
    api.get<Module[]>('/modules').then((r) => r.data),

  getById: (id: number) =>
    api.get<Module>(`/modules/${id}`).then((r) => r.data),

  getByDepartment: (departmentId: number) =>
    api.get<Module[]>(`/modules/department/${departmentId}`).then((r) => r.data),

  create: (data: CreateModuleRequest) =>
    api.post<Module>('/modules', data).then((r) => r.data),

  update: (id: number, data: Partial<CreateModuleRequest>) =>
    api.put<Module>(`/modules/${id}`, data).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/modules/${id}`).then((r) => r.data),
}
