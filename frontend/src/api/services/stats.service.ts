import api from '../axios.config'

export const statsService = {
  getDepartmentStats: (id: number) =>
    api.get(`/stats/department/${id}`).then((r) => r.data),

  getModuleStats: (id: number) =>
    api.get(`/stats/module/${id}`).then((r) => r.data),

  getSemesterStats: (id: number) =>
    api.get(`/stats/semester/${id}`).then((r) => r.data),

  getRankingByDepartment: (departmentId: number, semesterId: number) =>
    api.get(`/rankings/department/${departmentId}`, { params: { semesterId } }).then((r) => r.data),

  getRankingByGroup: (groupId: number, semesterId: number) =>
    api.get(`/rankings/group/${groupId}`, { params: { semesterId } }).then((r) => r.data),
}
