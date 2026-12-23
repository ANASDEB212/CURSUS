export interface Department {
  id: number
  name: string
  code: string
  headTeacherId?: number
  headTeacherName?: string
  academicYearId: number
  academicYearLabel: string
}

export interface CreateDepartmentRequest {
  name: string
  code: string
  academicYearId: number
  headTeacherId: number
}

export interface DepartmentSummary {
  departmentId: number
  departmentName: string
  groupCount: number
  studentCount: number
}
