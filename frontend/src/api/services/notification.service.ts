import api from '../axios.config'

export interface Notification {
  id: number
  type: string
  message: string
  isRead: boolean
  createdAt: string
}

export const notificationService = {
  getMyNotifications: () =>
    api.get<Notification[]>('/notifications/me').then((r) => r.data),

  markRead: (id: number) => api.put(`/notifications/${id}/read`),

  markAllRead: () => api.put('/notifications/read-all'),

  clearAll: () => api.delete('/notifications/me'),
}
