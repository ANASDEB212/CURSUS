import api from '../axios.config'
import type { Grade, CreateGradeRequest, RetakeGradeRequest } from '@/types/grade.types'

export const gradeService = {
  create: (data: CreateGradeRequest) =>
    api.post<Grade>('/grades', data).then((r) => r.data),

  update: (id: number, data: Partial<CreateGradeRequest>) =>
    api.put<Grade>(`/grades/${id}`, data).then((r) => r.data),

  retake: (id: number, data: RetakeGradeRequest) =>
    api.post<Grade>(`/grades/${id}/retake`, data).then((r) => r.data),

  getByStudent: (studentId: number) =>
    api.get<Grade[]>(`/grades/student/${studentId}`).then((r) => r.data),

  getByGroup: (groupId: number) =>
    api.get<Grade[]>(`/grades/group/${groupId}`).then((r) => r.data),

  deleteGrade: (id: number) =>
    api.delete(`/grades/${id}`).then((r) => r.data),

  deleteByGroupAndModule: (groupId: number, moduleId: number) =>
    api.delete(`/grades/group/${groupId}/module/${moduleId}`).then((r) => r.data),

  importExcel: (file: File, moduleId: number, groupId: number) => {
    const form = new FormData()
    form.append('file', file)
    form.append('moduleId', String(moduleId))
    form.append('groupId', String(groupId))
    return api.post('/grades/import/excel', form).then((r) => r.data)
  },

  downloadTemplate: (moduleId: number, groupId: number) =>
    api.get('/grades/import/template', {
      params: { moduleId, groupId },
      responseType: 'blob',
    }).then((r) => r.data),
}
