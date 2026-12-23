export const Role = {
  ROLE_ADMIN: 'ROLE_ADMIN',
  ROLE_HEAD_OF_DEPARTMENT: 'ROLE_HEAD_OF_DEPARTMENT',
  ROLE_TEACHER: 'ROLE_TEACHER',
  ROLE_STUDENT: 'ROLE_STUDENT',
} as const
export type Role = (typeof Role)[keyof typeof Role]

export const GradeStatus = {
  VALIDATED: 'VALIDATED',
  RETAKE: 'RETAKE',
  FAILED: 'FAILED',
} as const
export type GradeStatus = (typeof GradeStatus)[keyof typeof GradeStatus]

export const DeliberationResult = {
  VALIDATED: 'VALIDATED',
  COMPENSATED: 'COMPENSATED',
  FAILED: 'FAILED',
} as const
export type DeliberationResult = (typeof DeliberationResult)[keyof typeof DeliberationResult]

export const DeliberationStatus = {
  PENDING: 'PENDING',
  IN_PROGRESS: 'IN_PROGRESS',
  VALIDATED: 'VALIDATED',
  LOCKED: 'LOCKED',
} as const
export type DeliberationStatus = (typeof DeliberationStatus)[keyof typeof DeliberationStatus]

export const ClaimStatus = {
  PENDING: 'PENDING',
  UNDER_REVIEW: 'UNDER_REVIEW',
  ACCEPTED: 'ACCEPTED',
  REJECTED: 'REJECTED',
  CONFIRMED: 'CONFIRMED',
  REJECTED_FINAL: 'REJECTED_FINAL',
  CLOSED: 'CLOSED',
} as const
export type ClaimStatus = (typeof ClaimStatus)[keyof typeof ClaimStatus]

export const ClaimType = {
  CC: 'CC',
  TP: 'TP',
  EF: 'EF',
  NF_CALCUL: 'NF_CALCUL',
} as const
export type ClaimType = (typeof ClaimType)[keyof typeof ClaimType]

export const AcademicYearStatus = {
  UPCOMING: 'UPCOMING',
  ACTIVE: 'ACTIVE',
  ARCHIVED: 'ARCHIVED',
} as const
export type AcademicYearStatus = (typeof AcademicYearStatus)[keyof typeof AcademicYearStatus]

export const GradePeriodType = {
  NORMAL: 'NORMAL',
  RETAKE: 'RETAKE',
} as const
export type GradePeriodType = (typeof GradePeriodType)[keyof typeof GradePeriodType]
