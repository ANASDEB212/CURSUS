import api from '../axios.config'
import type { Group, CreateGroupRequest, GroupSummary } from '@/types/group.types'

export const groupService = {
  getAll: () =>
    api.get<Group[]>('/groups').then((r) => r.data),

  getByDepartment: (departmentId: number) =>
    api.get<Group[]>(`/groups/department/${departmentId}`).then((r) => r.data),

  getSummary: (id: number) =>
    api.get<GroupSummary>(`/groups/${id}/summary`).then((r) => r.data),

  create: (data: CreateGroupRequest) =>
    api.post<Group>('/groups', data).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/groups/${id}`).then((r) => r.data),
}
