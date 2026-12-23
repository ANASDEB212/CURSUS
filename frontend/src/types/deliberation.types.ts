import { DeliberationResult, DeliberationStatus } from './enums'

export interface Deliberation {
  id: number
  studentId: number
  studentName?: string
  studentCne?: string
  semesterId: number
  semesterName?: string
  semesterAverage?: number
  isCompensated?: boolean
  result?: DeliberationResult
  status?: DeliberationStatus
  deliberationDate?: string
  validatedBy?: string
  createdAt?: string
}

export interface DeliberationPV {
  id: number
  deliberationId: number
  generatedAt: string
  generatedBy: string
  signatureHash: string
}
