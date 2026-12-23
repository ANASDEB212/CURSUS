import { useQuery } from '@tanstack/react-query'
import { studentService } from '@/api/services/student.service'
import { exportService } from '@/api/services/export.service'
import { deliberationService } from '@/api/services/deliberation.service'
import { DeliberationStatus } from '@/types/enums'
import { Card, Table, Tag, Typography, Spin, Button, Statistic, Row, Col, Alert, App, Result } from 'antd'
import { DownloadOutlined, LockOutlined } from '@ant-design/icons'
import type { SemesterTranscript } from '@/types/student.types'

const { Title, Text } = Typography

const resultColor: Record<string, string> = {
  VALIDATED: 'green', COMPENSATED: 'orange', FAILED: 'red', PENDING: 'default',
}


export default function MyTranscript() {
  const { message } = App.useApp()
  const { data: myStudent, isLoading: loadingStudent, isError } = useQuery({
    queryKey: ['my-student'],
    queryFn: studentService.getMe,
  })

  const { data: transcript, isLoading: loadingTranscript } = useQuery({
    queryKey: ['my-transcript', myStudent?.id],
    queryFn: () => studentService.getTranscript(myStudent!.id),
    enabled: !!myStudent?.id,
  })

  const { data: deliberations = [] } = useQuery({
    queryKey: ['my-deliberations', myStudent?.id],
    queryFn: () => deliberationService.getByStudent(myStudent!.id),
    enabled: !!myStudent?.id,
    retry: false,
  })

  const gradeColumns = [
    { title: 'Code', dataIndex: 'moduleCode', key: 'moduleCode', width: 80 },
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    { title: 'CC', dataIndex: 'ccGrade', key: 'ccGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'TP', dataIndex: 'tpGrade', key: 'tpGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'EF', dataIndex: 'efGrade', key: 'efGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'NF Normal', dataIndex: 'nfNormal', key: 'nfNormal', width: 90, render: (v: number) => v ?? '—' },
    { title: 'Rattrapage', dataIndex: 'retakeGrade', key: 'retakeGrade', width: 90, render: (v: number) => v ?? '—' },
    {
      title: 'NF Final', dataIndex: 'nfFinal', key: 'nfFinal', width: 90,
      render: (v: number) => {
        if (v == null) return '—'
        return <Tag color={v < 4 ? 'red' : v < 10 ? 'orange' : 'green'}>{v}</Tag>
      },
    },
  ]

  if (loadingStudent) return <Spin size="large" style={{ display: 'block', margin: '80px auto' }} />

  if (isError) return (
    <Alert
      type="error"
      message="Impossible de charger votre relevé"
      description="Votre compte n'est pas encore lié à un dossier étudiant."
      style={{ maxWidth: 500, margin: '40px auto' }}
    />
  )

  const deliberationLocked = (deliberations as any[]).some(
    (d) => d.status === DeliberationStatus.LOCKED
  )

  if (!deliberationLocked) {
    return (
      <Result
        icon={<LockOutlined style={{ color: '#1677ff' }} />}
        title="Relevé non encore disponible"
        subTitle="Votre relevé de notes sera disponible une fois que toutes les validations de votre filière seront finalisées."
      />
    )
  }

  return (
    <div>
      <Card style={{ marginBottom: 16 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
          <div>
            <Title level={4} style={{ margin: 0 }}>Mon Relevé de Notes</Title>
            <Text type="secondary">CNE : {myStudent?.cne}</Text><br />
            <Text type="secondary">Groupe : {myStudent?.groupName ?? '—'} | Filière : {myStudent?.departmentName ?? '—'}</Text>
          </div>
          <div style={{ textAlign: 'right' }}>
            <Statistic
              title="Moyenne Cumulative"
              value={transcript?.cumulativeAverage ?? '—'}
              suffix="/ 20"
              valueStyle={{ color: (transcript?.cumulativeAverage ?? 0) >= 10 ? '#52c41a' : '#ff4d4f' }}
            />
          </div>
        </div>
      </Card>

      {loadingTranscript && <Spin size="large" style={{ display: 'block', margin: '40px auto' }} />}

      {transcript?.semesters.map((sem: SemesterTranscript) => (
        <Card key={sem.semesterId} style={{ marginBottom: 16 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
            <Title level={5} style={{ margin: 0 }}>
              Semestre {sem.semesterNumber} — {sem.semesterName}
            </Title>
            <Row gutter={16} align="middle">
              <Col><Statistic title="Moyenne" value={sem.semesterAverage ?? '—'} suffix="/ 20" /></Col>
              <Col>
                <Tag color={resultColor[sem.result ?? 'PENDING']}>
                  {sem.result ?? 'PENDING'}{sem.isCompensated ? ' (Compensé)' : ''}
                </Tag>
              </Col>
              {(sem.deliberationStatus === 'VALIDATED' || sem.deliberationStatus === 'LOCKED') && myStudent && (
                <Col>
                  <Button
                    size="small"
                    icon={<DownloadOutlined />}
                    onClick={async () => {
                      try {
                        await exportService.transcriptPdfBySemester(myStudent.id, sem.semesterId)
                      } catch (e: any) {
                        message.error(e?.message ?? 'Erreur lors du téléchargement du relevé')
                      }
                    }}
                  >
                    Relevé PDF
                  </Button>
                </Col>
              )}
            </Row>
          </div>
          <Table dataSource={sem.grades} columns={gradeColumns} rowKey="id" pagination={false} size="small" />
        </Card>
      ))}
    </div>
  )
}
