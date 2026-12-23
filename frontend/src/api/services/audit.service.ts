import api from '../axios.config'
import type { AuditLog } from '@/types/audit.types'

export const auditService = {
  getByUser: (userId: number) =>
    api.get<AuditLog[]>(`/audit/user/${userId}`).then((r) => r.data),

  getByGrade: (gradeId: number) =>
    api.get<AuditLog[]>(`/audit/grade/${gradeId}`).then((r) => r.data),

  getByEntity: (entityType: string, entityId: number) =>
    api.get<AuditLog[]>(`/audit/entity/${entityType}/${entityId}`).then((r) => r.data),
}
