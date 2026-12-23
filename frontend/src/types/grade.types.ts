import { GradeStatus } from './enums'

export interface Grade {
  id: number
  studentId?: number
  studentName?: string
  studentCne?: string
  moduleId: number
  moduleName: string
  moduleCode: string
  ccGrade?: number
  tpGrade?: number
  efGrade?: number
  nfNormal?: number
  retakeGrade?: number
  nfFinal?: number
  status?: GradeStatus
  isRetakeDone?: boolean
  hasTp?: boolean
  createdAt?: string
  updatedAt?: string
}

export interface CreateGradeRequest {
  studentId: number
  moduleId: number
  ccGrade?: number
  tpGrade?: number
  efGrade?: number
}

export interface RetakeGradeRequest {
  retakeGrade: number
}
