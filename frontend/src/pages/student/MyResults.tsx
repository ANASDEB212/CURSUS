import { useQuery } from '@tanstack/react-query'
import {
  Card, Tag, Typography, Spin, Alert, Row, Col, Statistic, Table, Divider, Result,
} from 'antd'
import { CheckCircleOutlined, CloseCircleOutlined, InfoCircleOutlined, LockOutlined } from '@ant-design/icons'
import { studentService } from '@/api/services/student.service'
import { deliberationService } from '@/api/services/deliberation.service'
import { DeliberationStatus } from '@/types/enums'
import type { SemesterTranscript, GradeInTranscript } from '@/types/student.types'

const { Title, Text } = Typography

const resultConfig: Record<string, { color: string; label: string; icon: React.ReactNode }> = {
  VALIDATED: {
    color: '#52c41a',
    label: 'VALIDÉ',
    icon: <CheckCircleOutlined />,
  },
  COMPENSATED: {
    color: '#fa8c16',
    label: 'COMPENSÉ',
    icon: <InfoCircleOutlined />,
  },
  FAILED: {
    color: '#f5222d',
    label: 'AJOURNÉ',
    icon: <CloseCircleOutlined />,
  },
}

const gradeColumns = [
  {
    title: 'Module',
    key: 'module',
    render: (_: unknown, r: GradeInTranscript) => (
      <span><Tag style={{ fontSize: 11 }}>{r.moduleCode}</Tag> {r.moduleName}</span>
    ),
  },
  {
    title: 'NF Final',
    dataIndex: 'nfFinal',
    key: 'nfFinal',
    width: 90,
    render: (v: number) => {
      if (v == null) return <span style={{ color: '#bbb' }}>—</span>
      const color = v < 4 ? '#f5222d' : v < 10 ? '#fa8c16' : '#52c41a'
      return <span style={{ fontWeight: 600, color }}>{v.toFixed(2)}</span>
    },
  },
  {
    title: 'Statut',
    dataIndex: 'status',
    key: 'status',
    width: 110,
    render: (v: string) => {
      const map: Record<string, { color: string; label: string }> = {
        VALIDATED: { color: 'green', label: 'Validé' },
        RETAKE: { color: 'orange', label: 'Rattrapage' },
        FAILED: { color: 'red', label: 'Ajourné' },
      }
      const cfg = map[v]
      return cfg ? <Tag color={cfg.color}>{cfg.label}</Tag> : <span>—</span>
    },
  },
]

export default function MyResults() {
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
  })

  if (loadingStudent) {
    return <Spin size="large" style={{ display: 'block', margin: '80px auto' }} />
  }

  if (isError) {
    return (
      <Alert
        type="error"
        message="Compte étudiant introuvable"
        description="Votre compte n'est pas encore lié à un dossier étudiant. Contactez l'administration."
        style={{ maxWidth: 500, margin: '40px auto' }}
      />
    )
  }

  const deliberationLocked = (deliberations as any[]).some(
    (d) => d.status === DeliberationStatus.LOCKED
  )

  if (!deliberationLocked) {
    return (
      <Result
        icon={<LockOutlined style={{ color: '#1677ff' }} />}
        title="Résultats non encore disponibles"
        subTitle="Les résultats de délibération seront publiés une fois que toutes les validations de votre filière seront finalisées."
      />
    )
  }

  const semesters: SemesterTranscript[] = transcript?.semesters ?? []

  return (
    <div>
      <Card style={{ marginBottom: 20 }}>
        <Row gutter={24} align="middle">
          <Col flex="auto">
            <Title level={4} style={{ margin: 0 }}>
              Mes Résultats de Délibération
            </Title>
            <Text type="secondary">
              {myStudent?.firstName} {myStudent?.lastName} — CNE : {myStudent?.cne}
            </Text>
            <br />
            <Text type="secondary">
              Groupe : {myStudent?.groupName ?? '—'} | Filière : {myStudent?.departmentName ?? '—'}
            </Text>
          </Col>
          {transcript?.cumulativeAverage != null && (
            <Col>
              <Statistic
                title="Moyenne Générale"
                value={Number(transcript.cumulativeAverage).toFixed(2)}
                suffix="/ 20"
                valueStyle={{
                  color: Number(transcript.cumulativeAverage) >= 10 ? '#52c41a' : '#f5222d',
                  fontSize: 28,
                }}
              />
            </Col>
          )}
        </Row>
      </Card>

      {(loadingTranscript) && (
        <Spin size="large" style={{ display: 'block', margin: '40px auto' }} />
      )}

      {semesters.map((sem) => {
        const deliberation = deliberations.find((d) => d.semesterId === sem.semesterId)
        const cfg = resultConfig[sem.result ?? '']

        return (
          <Card key={sem.semesterId} style={{ marginBottom: 16 }}>
            <Row gutter={[24, 16]} align="middle" style={{ marginBottom: 16 }}>
              <Col flex="auto">
                <Title level={5} style={{ margin: 0 }}>
                  Semestre {sem.semesterNumber} — {sem.semesterName}
                </Title>
                {deliberation?.deliberationDate && (
                  <Text type="secondary" style={{ fontSize: 12 }}>
                    Délibéré le {new Date(deliberation.deliberationDate).toLocaleDateString('fr-FR')}
                  </Text>
                )}
              </Col>

              <Col>
                <Statistic
                  title="Moyenne"
                  value={sem.semesterAverage != null ? Number(sem.semesterAverage).toFixed(2) : '—'}
                  suffix="/ 20"
                  valueStyle={{
                    color: (sem.semesterAverage ?? 0) >= 10 ? '#52c41a' : '#f5222d',
                    fontSize: 22,
                  }}
                />
              </Col>

              {cfg && (
                <Col>
                  <div
                    style={{
                      background: cfg.color + '15',
                      border: `1px solid ${cfg.color}`,
                      borderRadius: 8,
                      padding: '8px 20px',
                      textAlign: 'center',
                    }}
                  >
                    <div style={{ color: cfg.color, fontSize: 22 }}>{cfg.icon}</div>
                    <div style={{ color: cfg.color, fontWeight: 700, fontSize: 13 }}>
                      {cfg.label}
                    </div>
                    {sem.isCompensated && (
                      <div style={{ color: '#fa8c16', fontSize: 11 }}>par compensation</div>
                    )}
                  </div>
                </Col>
              )}

              {!cfg && (
                <Col>
                  <Tag color="default">En attente de délibération</Tag>
                </Col>
              )}
            </Row>

            <Divider style={{ margin: '8px 0 12px' }} />

            <Table
              dataSource={sem.grades}
              columns={gradeColumns}
              rowKey="id"
              pagination={false}
              size="small"
              locale={{ emptyText: 'Aucune note saisie' }}
            />
          </Card>
        )
      })}

      {semesters.length === 0 && !loadingTranscript && (
        <Alert
          type="info"
          message="Aucun résultat disponible"
          description="Vos notes n'ont pas encore été publiées. Revenez après la délibération."
        />
      )}
    </div>
  )
}
