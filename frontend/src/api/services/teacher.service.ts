import api from '../axios.config'
import type { Teacher, CreateTeacherRequest, UpdateTeacherRequest, TeacherModuleAssignment, TeacherSummary } from '@/types/teacher.types'

export const teacherService = {
  getAll: () =>
    api.get<Teacher[]>('/teachers').then((r) => r.data),

  getMyModules: () =>
    api.get<TeacherModuleAssignment[]>('/teachers/me/modules').then((r) => r.data),

  getSummary: (id: number) =>
    api.get<TeacherSummary>(`/teachers/${id}/summary`).then((r) => r.data),

  create: (data: CreateTeacherRequest) =>
    api.post<Teacher>('/teachers', data).then((r) => r.data),

  update: (id: number, data: UpdateTeacherRequest) =>
    api.put<Teacher>(`/teachers/${id}`, data).then((r) => r.data),

  setEnabled: (id: number, enabled: boolean) =>
    api.patch<Teacher>(`/teachers/${id}/enabled`, { enabled }).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/teachers/${id}`).then((r) => r.data),

  downloadImportTemplate: () =>
    api.get('/teachers/import/template', { responseType: 'blob' }).then((r) => r.data as Blob),

  importExcel: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return api.post('/teachers/import/excel', form).then((r) => r.data)
  },
}
