export interface Student {
  id: number
  cne: string
  cin?: string
  firstName: string
  lastName: string
  birthDate?: string
  phone?: string
  email?: string
  username?: string
  groupId?: number
  groupName?: string
  departmentName?: string
  academicYearLabel?: string
  academicYearId?: number
  userId?: number
  createdAt?: string
  enabled?: boolean
}

export interface UpdateStudentRequest {
  firstName: string
  lastName: string
  email?: string
  cin?: string
  phone?: string
  birthDate?: string
  groupId?: number
}

export interface CreateStudentRequest {
  cne: string
  cin?: string
  firstName: string
  lastName: string
  birthDate?: string
  groupId?: number
  academicYearId?: number
  username: string
  email: string
  password: string
}

export interface StudentImportResult {
  totalRows: number
  importedRows: number
  errorRows: number
  errors: string[]
}

export interface TranscriptResponse {
  studentId: number
  studentCne: string
  firstName: string
  lastName: string
  birthDate?: string
  groupName?: string
  departmentName?: string
  academicYearLabel?: string
  cumulativeAverage?: number
  semesters: SemesterTranscript[]
}

export interface SemesterTranscript {
  semesterId: number
  semesterName: string
  semesterNumber: number
  semesterAverage?: number
  result?: string
  deliberationStatus?: string
  isCompensated?: boolean
  grades: GradeInTranscript[]
}

export interface GradeInTranscript {
  id: number
  moduleId: number
  moduleName: string
  moduleCode: string
  ccGrade?: number
  tpGrade?: number
  efGrade?: number
  nfNormal?: number
  retakeGrade?: number
  nfFinal?: number
  status?: string
  isRetakeDone?: boolean
}
