import api from '../axios.config'
import type { GradePeriod, CreateGradePeriodRequest, ExtendGradePeriodRequest } from '@/types/gradePeriod.types'

export const gradePeriodService = {
  getAll: () =>
    api.get<GradePeriod[]>('/grade-periods').then((r) => r.data),

  getActive: () =>
    api.get<GradePeriod[]>('/grade-periods/active').then((r) => r.data),

  create: (data: CreateGradePeriodRequest) =>
    api.post<GradePeriod>('/grade-periods', data).then((r) => r.data),

  delete: (id: number) =>
    api.delete(`/grade-periods/${id}`),

  lock: (id: number) =>
    api.put<GradePeriod>(`/grade-periods/${id}/lock`).then((r) => r.data),

  unlock: (id: number) =>
    api.put<GradePeriod>(`/grade-periods/${id}/unlock`).then((r) => r.data),

  extend: (id: number, data: ExtendGradePeriodRequest) =>
    api.put<GradePeriod>(`/grade-periods/${id}/extend`, data).then((r) => r.data),

  hasClosed: () =>
    api.get<boolean>('/grade-periods/has-closed').then((r) => r.data),
}
