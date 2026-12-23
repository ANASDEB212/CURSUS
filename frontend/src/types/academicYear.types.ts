export interface AcademicYear {
  id: number
  label: string
  startDate?: string
  endDate?: string
  isCurrent?: boolean
  status?: string
}

export interface AcademicYearSummary {
  academicYearId: number
  academicYearLabel: string
  status: string
  groupCount: number
  studentCount: number
  semesterCount: number
  moduleCount: number
  gradeCount: number
  deliberationCount: number
  claimCount: number
}
