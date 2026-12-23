import React from 'react'
import { Card, Col, Row, Statistic, Typography, List, Tag, theme } from 'antd'
import {
  UserOutlined,
  TeamOutlined,
  BookOutlined,
  FileTextOutlined,
  CheckCircleOutlined,
  ExceptionOutlined,
  TrophyOutlined,
  ClockCircleOutlined,
} from '@ant-design/icons'
import { useQuery } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '@/contexts/AuthContext'
import { Role, DeliberationStatus } from '@/types/enums'
import { studentService } from '@/api/services/student.service'
import { useMyDepartment } from '@/hooks/useMyDepartment'
import { teacherService } from '@/api/services/teacher.service'
import { departmentService } from '@/api/services/department.service'
import { moduleService } from '@/api/services/module.service'
import { gradeService } from '@/api/services/grade.service'
import { claimService } from '@/api/services/claim.service'
import { statsService } from '@/api/services/stats.service'
import { deliberationService } from '@/api/services/deliberation.service'
import { authService } from '@/api/services/auth.service'

const { Title, Text } = Typography

function getGreeting(): string {
  const h = new Date().getHours()
  if (h >= 5 && h < 12) return 'Bonjour'
  if (h >= 12 && h < 18) return 'Bon après-midi'
  if (h >= 18 && h < 24) return 'Bonsoir'
  return 'Bonne nuit'
}

const roleLabel: Record<Role, string> = {
  [Role.ROLE_ADMIN]: 'Administrateur',
  [Role.ROLE_HEAD_OF_DEPARTMENT]: 'Chef de Filière',
  [Role.ROLE_TEACHER]: 'Enseignant',
  [Role.ROLE_STUDENT]: 'Étudiant',
}

function AdminDashboard() {
  const navigate = useNavigate()
  const { data: students = [] } = useQuery({ queryKey: ['students'], queryFn: studentService.getAll })
  const { data: teachers = [] } = useQuery({ queryKey: ['teachers'], queryFn: teacherService.getAll })
  const { data: departments = [] } = useQuery({ queryKey: ['departments'], queryFn: departmentService.getAll })
  const { data: modules = [] } = useQuery({ queryKey: ['modules'], queryFn: moduleService.getAll })

  const cards = [
    { title: 'Étudiants',   value: students.length,    icon: <UserOutlined style={{ color: '#1677ff' }} />, path: '/students' },
    { title: 'Enseignants', value: teachers.length,    icon: <TeamOutlined style={{ color: '#52c41a' }} />, path: '/teachers' },
    { title: 'Filières',    value: departments.length, icon: <BookOutlined style={{ color: '#722ed1' }} />, path: '/departments' },
    { title: 'Modules',     value: modules.length,     icon: <FileTextOutlined style={{ color: '#fa8c16' }} />, path: '/modules' },
  ]

  return (
    <Row gutter={[16, 16]}>
      {cards.map(({ title, value, icon, path }, i) => (
        <Col key={path} xs={24} sm={12} lg={6}>
          <Card
            hoverable
            className="stagger-card"
            style={{ cursor: 'pointer', animationDelay: `${i * 80}ms` }}
            onClick={() => navigate(path)}
          >
            <Statistic title={title} value={value} prefix={icon} />
          </Card>
        </Col>
      ))}
    </Row>
  )
}

function QuickAccessCard({ title, description, icon, path }: {
  title: string; description: string; icon: React.ReactNode; path: string
}) {
  const navigate = useNavigate()
  const { token } = theme.useToken()
  return (
    <Card
      hoverable
      onClick={() => navigate(path)}
      style={{ cursor: 'pointer', borderColor: token.colorBorderSecondary }}
    >
      <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
        {icon}
        <div>
          <div style={{ fontWeight: 600, fontSize: 15 }}>{title}</div>
          <div style={{ color: token.colorTextSecondary, fontSize: 12 }}>{description}</div>
        </div>
      </div>
    </Card>
  )
}

function HeadDashboard() {
  const { myDepartment: dept } = useMyDepartment()

  const { data: deptStudents = [] } = useQuery({
    queryKey: ['students-by-dept', dept?.id],
    queryFn: () => studentService.getByDepartment(dept!.id),
    enabled: !!dept?.id,
  })

  const { data: deptStats } = useQuery({
    queryKey: ['dept-stats', dept?.id],
    queryFn: () => statsService.getDepartmentStats(dept!.id),
    enabled: !!dept?.id,
    retry: false,
  })

  const { data: claims = [] } = useQuery({
    queryKey: ['claims-all'],
    queryFn: () => claimService.getMy(),
  })

  const pending = (claims as any[]).filter(
    (c) => c.status === 'PENDING' || c.status === 'UNDER_REVIEW'
  ).length

  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} sm={12} lg={8}>
        <Card>
          <Statistic
            title="Étudiants de ma filière"
            value={deptStudents.length}
            prefix={<UserOutlined style={{ color: '#1677ff' }} />}
          />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <Card>
          <Statistic
            title="Réclamations en cours"
            value={pending}
            prefix={<ClockCircleOutlined style={{ color: '#faad14' }} />}
          />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <QuickAccessCard
          title="Délibérations"
          description="Gérer les délibérations"
          icon={<CheckCircleOutlined style={{ color: '#52c41a', fontSize: 24 }} />}
          path="/deliberations"
        />
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <QuickAccessCard
          title="Statistiques"
          description="Consulter les statistiques de la filière"
          icon={<TrophyOutlined style={{ color: '#1677ff', fontSize: 24 }} />}
          path="/stats"
        />
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <QuickAccessCard
          title="Classements"
          description="Consulter le classement des étudiants"
          icon={<TeamOutlined style={{ color: '#722ed1', fontSize: 24 }} />}
          path="/rankings"
        />
      </Col>
    </Row>
  )
}

function TeacherDashboard() {
  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} sm={12} lg={8}>
        <QuickAccessCard
          title="Notes"
          description="Saisir et gérer les notes des étudiants"
          icon={<FileTextOutlined style={{ color: '#1677ff', fontSize: 24 }} />}
          path="/grades"
        />
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <QuickAccessCard
          title="Réclamations"
          description="Traiter les réclamations des étudiants"
          icon={<ExceptionOutlined style={{ color: '#faad14', fontSize: 24 }} />}
          path="/claims/staff"
        />
      </Col>
    </Row>
  )
}

function StudentDashboard() {
  const navigate = useNavigate()
  const { data: myStudent, isSuccess } = useQuery({
    queryKey: ['my-student'],
    queryFn: studentService.getMe,
  })

  const { data: myGrades = [] } = useQuery({
    queryKey: ['my-grades', myStudent?.id],
    queryFn: () => gradeService.getByStudent(myStudent!.id),
    enabled: !!myStudent?.id,
  })

  const { data: myClaims = [] } = useQuery({
    queryKey: ['my-claims'],
    queryFn: claimService.getMy,
  })

  const { data: myDeliberations = [] } = useQuery({
    queryKey: ['my-deliberations', myStudent?.id],
    queryFn: () => deliberationService.getByStudent(myStudent!.id),
    enabled: !!myStudent?.id,
    retry: false,
  })

  const deliberationLocked = (myDeliberations as any[]).some(
    (d) => d.status === DeliberationStatus.LOCKED
  )

  const gradesWithNote = (myGrades as any[]).filter((g) => g.nfFinal != null)
  const average = deliberationLocked && gradesWithNote.length > 0
    ? (gradesWithNote.reduce((sum: number, g: any) => sum + parseFloat(g.nfFinal), 0) / gradesWithNote.length).toFixed(2)
    : '—'

  const pendingClaims = (myClaims as any[]).filter(
    (c) => c.status === 'PENDING' || c.status === 'UNDER_REVIEW'
  ).length

  const recentGrades = (myGrades as any[]).slice(0, 5)

  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} sm={12} lg={6}>
        <Card hoverable style={{ cursor: 'pointer' }} onClick={() => navigate('/my-grades')}>
          <Statistic
            title="Modules notés"
            value={gradesWithNote.length}
            suffix={`/ ${myGrades.length}`}
            prefix={<FileTextOutlined style={{ color: '#1677ff' }} />}
          />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card hoverable style={{ cursor: 'pointer' }} onClick={() => navigate('/my-results')}>
          <Statistic
            title="Moyenne générale"
            value={average}
            suffix={average !== '—' ? '/ 20' : ''}
            prefix={<TrophyOutlined style={{ color: '#faad14' }} />}
          />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card hoverable style={{ cursor: 'pointer' }} onClick={() => navigate('/my-claims')}>
          <Statistic
            title="Réclamations"
            value={(myClaims as any[]).length}
            prefix={<ExceptionOutlined style={{ color: '#fa8c16' }} />}
          />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card hoverable style={{ cursor: 'pointer' }} onClick={() => navigate('/my-claims')}>
          <Statistic
            title="En attente"
            value={pendingClaims}
            prefix={<ClockCircleOutlined style={{ color: pendingClaims > 0 ? '#faad14' : '#52c41a' }} />}
          />
        </Card>
      </Col>

      {isSuccess && recentGrades.length > 0 && (
        <Col xs={24} lg={12}>
          <Card title="Dernières notes" size="small">
            <List
              size="small"
              dataSource={recentGrades}
              renderItem={(g: any) => (
                <List.Item
                  extra={
                    <Tag color={g.nfFinal >= 10 ? 'success' : 'error'}>
                      {g.nfFinal ?? '—'} / 20
                    </Tag>
                  }
                >
                  <Text>{g.moduleName} <Text type="secondary">({g.moduleCode})</Text></Text>
                </List.Item>
              )}
            />
          </Card>
        </Col>
      )}
    </Row>
  )
}

export default function Dashboard() {
  const { user } = useAuth()

  const { data: profile } = useQuery({
    queryKey: ['my-profile'],
    queryFn: authService.getProfile,
  })

  const isAdmin = user?.role === Role.ROLE_ADMIN
  const fullName = profile
    ? isAdmin
      ? (profile.firstName || profile.lastName || user?.username)
      : [profile.lastName, profile.firstName].filter(Boolean).join(' ') || user?.username
    : user?.username

  const content = () => {
    switch (user?.role) {
      case Role.ROLE_ADMIN: return <AdminDashboard />
      case Role.ROLE_HEAD_OF_DEPARTMENT: return <HeadDashboard />
      case Role.ROLE_TEACHER: return <TeacherDashboard />
      case Role.ROLE_STUDENT: return <StudentDashboard />
      default: return null
    }
  }

  return (
    <div>
      <Title level={4} style={{ marginBottom: 4 }}>
        {getGreeting()}, {fullName}
      </Title>
      <Text type="secondary" style={{ display: 'block', marginBottom: 24 }}>
        {roleLabel[user?.role as Role]} — CURSUS
      </Text>
      {content()}
    </div>
  )
}
