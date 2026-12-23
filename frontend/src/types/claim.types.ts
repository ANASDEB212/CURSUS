import { ClaimStatus, ClaimType, GradePeriodType } from './enums'

export interface Claim {
  id: number
  studentId: number
  studentName?: string
  studentCne?: string
  gradeId: number
  moduleId: number
  moduleName?: string
  semesterId: number
  semesterName?: string
  type: ClaimType
  description?: string
  requestedGrade?: number
  teacherComment?: string
  teacherDecision?: string
  teacherReviewedAt?: string
  headComment?: string
  headDecision?: string
  headReviewedAt?: string
  oldGrade?: number
  newGrade?: number
  correctionAppliedAt?: string
  status: ClaimStatus
  createdAt?: string
  updatedAt?: string
}

export interface ClaimRequest {
  gradeId: number
  type: ClaimType
  periodType: GradePeriodType
  description?: string
  requestedGrade?: number
}

export interface ClaimPeriod {
  id: number
  semesterId: number
  semesterName?: string
  type: GradePeriodType
  openDate: string
  closeDate: string
  isActive: boolean
  createdAt?: string
}
