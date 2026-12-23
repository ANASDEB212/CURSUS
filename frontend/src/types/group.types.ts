export interface Group {
  id: number
  name: string
  departmentId: number
  departmentName?: string
  academicYearId?: number
  academicYearLabel?: string
}

export interface CreateGroupRequest {
  name: string
  departmentId: number
  academicYearId: number
}

export interface GroupSummary {
  groupId: number
  groupName: string
  studentCount: number
  gradeCount: number
  deliberationCount: number
  absenceCount: number
  claimCount: number
}
