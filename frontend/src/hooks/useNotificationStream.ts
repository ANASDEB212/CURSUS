import { useEffect } from 'react'
import { useQueryClient } from '@tanstack/react-query'

export function useNotificationStream() {
  const qc = useQueryClient()

  useEffect(() => {
    const token = localStorage.getItem('accessToken')
    if (!token) return

    const url = `/api/notifications/stream?token=${encodeURIComponent(token)}`
    const es = new EventSource(url)

    es.addEventListener('notification', () => {
      qc.invalidateQueries({ queryKey: ['notifications'] })
    })

    // onerror is normal on disconnect — EventSource auto-reconnects
    return () => es.close()
  }, [qc])
}
