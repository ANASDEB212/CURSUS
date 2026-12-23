import { Badge, Dropdown, List, Button, Empty, Popconfirm, Space } from 'antd'
import { BellOutlined, CheckOutlined, DeleteOutlined } from '@ant-design/icons'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { notificationService, type Notification } from '@/api/services/notification.service'

export default function NotificationBell() {
  const qc = useQueryClient()

  const { data: notifications = [] } = useQuery({
    queryKey: ['notifications'],
    queryFn: notificationService.getMyNotifications,
    refetchOnWindowFocus: true,
    refetchInterval: 5000,
  })

  const markAllRead = useMutation({
    mutationFn: notificationService.markAllRead,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  })

  const clearAll = useMutation({
    mutationFn: notificationService.clearAll,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  })

  const unread = notifications.filter((n: Notification) => !n.isRead).length

  const overlay = (
    <div style={{
      width: 320,
      background: '#fff',
      borderRadius: 8,
      boxShadow: '0 6px 16px rgba(0,0,0,0.12)',
      overflow: 'hidden',
    }}>
      <div style={{
        padding: '12px 16px',
        borderBottom: '1px solid #f0f0f0',
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'center',
        fontWeight: 600,
      }}>
        Notifications
        {notifications.length > 0 && (
          <Space size={4}>
            {unread > 0 && (
              <Button size="small" icon={<CheckOutlined />} onClick={() => markAllRead.mutate()}>
                Tout lire
              </Button>
            )}
            <Popconfirm
              title="Supprimer toutes les notifications ?"
              onConfirm={() => clearAll.mutate()}
              okText="Supprimer" okButtonProps={{ danger: true }} cancelText="Annuler"
            >
              <Button size="small" danger icon={<DeleteOutlined />} />
            </Popconfirm>
          </Space>
        )}
      </div>
      {notifications.length === 0 ? (
        <Empty description="Aucune notification" style={{ padding: 24 }} />
      ) : (
        <List
          dataSource={notifications.slice(0, 8)}
          renderItem={(n: Notification) => (
            <List.Item style={{ padding: '10px 16px', background: n.isRead ? '#fff' : '#e6f4ff' }}>
              <List.Item.Meta description={<span style={{ fontSize: 12 }}>{n.message}</span>} />
            </List.Item>
          )}
          style={{ maxHeight: 320, overflowY: 'auto' }}
        />
      )}
    </div>
  )

  return (
    <Dropdown dropdownRender={() => overlay} trigger={['click']} placement="bottomRight">
      <Badge count={unread} size="small">
        <Button type="text" icon={<BellOutlined style={{ fontSize: 18 }} />} />
      </Badge>
    </Dropdown>
  )
}
