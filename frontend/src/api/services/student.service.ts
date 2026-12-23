import api from '../axios.config'
import type { Student, CreateStudentRequest, UpdateStudentRequest, TranscriptResponse, StudentImportResult } from '@/types/student.types'

export const studentService = {
  getAll: () => api.get<Student[]>('/students').then((r) => r.data),

  getByDepartment: (departmentId: number) =>
    api.get<Student[]>(`/students/department/${departmentId}`).then((r) => r.data),

  getMe: () => api.get<Student>('/students/me').then((r) => r.data),

  create: (data: CreateStudentRequest) =>
    api.post<Student>('/students', data).then((r) => r.data),

  update: (id: number, data: UpdateStudentRequest) =>
    api.put<Student>(`/students/${id}`, data).then((r) => r.data),

  setEnabled: (id: number, enabled: boolean) =>
    api.patch<Student>(`/students/${id}/enabled`, { enabled }).then((r) => r.data),

  delete: (id: number) => api.delete(`/students/${id}`),

  changeGroup: (id: number, groupId: number) =>
    api.put<Student>(`/students/${id}/group`, { groupId }).then((r) => r.data),

  getTranscript: (id: number) =>
    api.get<TranscriptResponse>(`/students/${id}/transcript`).then((r) => r.data),

  downloadImportTemplate: () =>
    api.get('/students/import/template', { responseType: 'blob' }).then((r) => r.data as Blob),

  importExcel: (file: File, groupId: number, academicYearId: number) => {
    const form = new FormData()
    form.append('file', file)
    return api.post<StudentImportResult>(
      `/students/import/excel?groupId=${groupId}&academicYearId=${academicYearId}`,
      form
    ).then((r) => r.data)
  },
}
