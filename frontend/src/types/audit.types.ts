export interface AuditLog {
  id: number
  action: string
  entityType: string
  entityId: number
  performedByUsername: string
  performedAt: string
  oldValue?: string
  newValue?: string
  ipAddress?: string
}
