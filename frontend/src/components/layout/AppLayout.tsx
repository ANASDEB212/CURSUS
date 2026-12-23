import { useState } from 'react'
import { Layout, Menu, Avatar, Dropdown, Space, Button } from 'antd'
import {
  DashboardOutlined,
  UserOutlined,
  BookOutlined,
  FileTextOutlined,
  LogoutOutlined,
  TeamOutlined,
  BarChartOutlined,
  ExceptionOutlined,
  CalendarOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  ApartmentOutlined,
  ScheduleOutlined,
  TrophyOutlined,
} from '@ant-design/icons'
import { useNavigate, useLocation, Outlet } from 'react-router-dom'
import { useAuth } from '@/contexts/AuthContext'
import { Role } from '@/types/enums'
import NotificationBell from '@/components/notification/NotificationBell'
import { useNotificationStream } from '@/hooks/useNotificationStream'

const { Header, Sider, Content } = Layout

function getMenuItems(role: Role) {
  const base = [
    { key: '/dashboard', icon: <DashboardOutlined />, label: 'Dashboard' },
  ]

  if (role === Role.ROLE_ADMIN) {
    return [
      ...base,
      { key: '/students', icon: <UserOutlined />, label: 'Étudiants' },
      { key: '/teachers', icon: <TeamOutlined />, label: 'Enseignants' },
      { key: '/departments', icon: <BookOutlined />, label: 'Filières' },
      { key: '/modules', icon: <FileTextOutlined />, label: 'Modules' },
      { key: '/semesters', icon: <CalendarOutlined />, label: 'Semestres' },
      { key: '/groups', icon: <ApartmentOutlined />, label: 'Groupes' },
      { key: '/academic-years', icon: <CalendarOutlined />, label: 'Années académiques' },
      { key: '/grade-periods', icon: <ScheduleOutlined />, label: 'Périodes de saisie' },
      { key: '/grades', icon: <FileTextOutlined />, label: 'Notes' },
      { key: '/claims', icon: <ExceptionOutlined />, label: 'Réclamations' },
      { key: '/audit', icon: <FileTextOutlined />, label: 'Audit' },
    ]
  }

  if (role === Role.ROLE_HEAD_OF_DEPARTMENT) {
    return [
      ...base,
      { key: '/students', icon: <UserOutlined />, label: 'Étudiants' },
      { key: '/grades', icon: <FileTextOutlined />, label: 'Notes' },
      { key: '/deliberations', icon: <FileTextOutlined />, label: 'Délibérations' },
      { key: '/claims/staff', icon: <ExceptionOutlined />, label: 'Réclamations' },
      { key: '/stats', icon: <BarChartOutlined />, label: 'Statistiques' },
      { key: '/rankings', icon: <TrophyOutlined />, label: 'Classements' },
    ]
  }

  if (role === Role.ROLE_TEACHER) {
    return [
      ...base,
      { key: '/grades', icon: <FileTextOutlined />, label: 'Notes' },
      { key: '/claims/staff', icon: <ExceptionOutlined />, label: 'Réclamations' },
    ]
  }

  if (role === Role.ROLE_STUDENT) {
    return [
      ...base,
      { key: '/my-grades', icon: <FileTextOutlined />, label: 'Mes Notes' },
      { key: '/my-results', icon: <TrophyOutlined />, label: 'Mes Résultats' },
      { key: '/my-transcript', icon: <FileTextOutlined />, label: 'Mon Relevé' },
      { key: '/my-claims', icon: <ExceptionOutlined />, label: 'Mes Réclamations' },
    ]
  }

  return base
}

export default function AppLayout() {
  const [collapsed, setCollapsed] = useState(false)
  const { user, logout } = useAuth()
  useNotificationStream()
  const navigate = useNavigate()
  const location = useLocation()

  const menuItems = user ? getMenuItems(user.role) : []

  const userMenu = {
    items: [
      { key: 'profile', icon: <UserOutlined />, label: 'Mon profil' },
      { key: 'logout', icon: <LogoutOutlined />, label: 'Déconnexion', danger: true },
    ],
    onClick: ({ key }: { key: string }) => {
      if (key === 'logout') logout()
      if (key === 'profile') navigate('/profile')
    },
  }

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Sider
        trigger={null}
        collapsible
        collapsed={collapsed}
        style={{ background: '#001529', position: 'relative' }}
        width={220}
      >
        <div style={{
          height: collapsed ? 64 : 122,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          padding: '10px 12px',
          borderBottom: '1px solid rgba(255,255,255,0.1)',
          overflow: 'hidden',
          transition: 'height 0.2s',
        }}>
          {collapsed ? (
            <img src="/cursus_icon.png" alt="CURSUS" style={{ height: 36, width: 36, borderRadius: 8 }} />
          ) : (
            <>
              <img
                src="/cursus_logo.png"
                alt="CURSUS"
                style={{ width: 116, height: 58, objectFit: 'contain', marginBottom: 6, padding: 6, background: '#fff', borderRadius: 8 }}
              />
              <span style={{ color: '#fff', fontWeight: 700, fontSize: 14, lineHeight: 1.3 }}>
                Plateforme académique
              </span>
              <span style={{ color: 'rgba(255,255,255,0.45)', fontSize: 10, lineHeight: 1.3 }}>
                Gestion des Notes
              </span>
            </>
          )}
        </div>
        <Menu
          theme="dark"
          mode="inline"
          selectedKeys={[location.pathname]}
          items={menuItems}
          onClick={({ key }) => navigate(key)}
          style={{ marginTop: 8 }}
        />
      </Sider>

      <Layout>
        <Header style={{
          background: '#fff',
          padding: '0 24px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          boxShadow: '0 2px 8px rgba(0,21,41,0.07)',
          borderBottom: '1px solid #e8ecf4',
          position: 'sticky',
          top: 0,
          zIndex: 100,
        }}>
          <Button
            type="text"
            icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
            onClick={() => setCollapsed(!collapsed)}
            style={{ fontSize: 16 }}
          />
          <Space size={16}>
            <NotificationBell />
            <Dropdown menu={userMenu} placement="bottomRight">
              <Space style={{ cursor: 'pointer', padding: '4px 8px', borderRadius: 8, transition: 'background 0.2s' }}
                onMouseEnter={e => (e.currentTarget.style.background = '#f0f2f5')}
                onMouseLeave={e => (e.currentTarget.style.background = 'transparent')}
              >
                <Avatar icon={<UserOutlined />} style={{ backgroundColor: '#003a8c' }} />
                <span style={{ fontWeight: 500 }}>{user?.username}</span>
              </Space>
            </Dropdown>
          </Space>
        </Header>

        <Content style={{ margin: '24px', background: '#f0f2f5', minHeight: 280 }}>
          <div key={location.pathname} className="page-enter">
            <Outlet />
          </div>
        </Content>
      </Layout>
    </Layout>
  )
}
