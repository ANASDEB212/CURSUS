import api from '../axios.config'
import type { TeacherModuleAssignment, UpdateTeacherModuleRequest } from '@/types/teacher.types'

export const teacherModuleService = {
  getAll: () =>
    api.get<TeacherModuleAssignment[]>('/teacher-modules').then((r) => r.data),

  getByTeacher: (teacherId: number) =>
    api.get<TeacherModuleAssignment[]>(`/teacher-modules/teacher/${teacherId}`).then((r) => r.data),

  assign: (data: { teacherId: number; moduleId: number; groupId: number }) =>
    api.post<TeacherModuleAssignment>('/teacher-modules', data).then((r) => r.data),

  update: (data: UpdateTeacherModuleRequest) =>
    api.put<TeacherModuleAssignment>('/teacher-modules', data).then((r) => r.data),

  unassign: (teacherId: number, moduleId: number, groupId: number) =>
    api.delete('/teacher-modules', { params: { teacherId, moduleId, groupId } }),
}
