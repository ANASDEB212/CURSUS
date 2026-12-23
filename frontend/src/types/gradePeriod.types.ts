import { GradePeriodType } from './enums'

export interface GradePeriod {
  id: number
  semesterId: number
  semesterName: string
  type: GradePeriodType
  openDate: string
  closeDate: string
  isLocked: boolean
  createdAt?: string
}

export interface CreateGradePeriodRequest {
  semesterId: number
  type: GradePeriodType
  openDate: string
  closeDate: string
}

export interface ExtendGradePeriodRequest {
  openDate: string
  closeDate: string
}
