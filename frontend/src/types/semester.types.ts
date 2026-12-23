export interface Semester {
  id: number
  name: string
  number: number
  academicYearId: number
  academicYearLabel?: string
  startDate?: string
  endDate?: string
}

export interface CreateSemesterRequest {
  name: string
  number: number
  academicYearId: number
  startDate?: string
  endDate?: string
}

export interface SemesterSummary {
  semesterId: number
  semesterName: string
  moduleCount: number
  gradeCount: number
  deliberationCount: number
  claimCount: number
  absenceCount: number
}
