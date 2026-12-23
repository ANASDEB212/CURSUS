import { Card, Table, Tag, Typography, Spin, Button, Statistic, Row, Col, App } from 'antd'
import { DownloadOutlined, ArrowLeftOutlined } from '@ant-design/icons'
import { useQuery } from '@tanstack/react-query'
import { useParams, useNavigate } from 'react-router-dom'
import { studentService } from '@/api/services/student.service'
import { exportService } from '@/api/services/export.service'
import type { GradeInTranscript, SemesterTranscript } from '@/types/student.types'

const { Title, Text } = Typography

const resultColor: Record<string, string> = {
  VALIDATED: 'green',
  COMPENSATED: 'orange',
  FAILED: 'red',
  PENDING: 'default',
}


export default function StudentTranscript() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const studentId = Number(id)
  const { message } = App.useApp()

  const { data, isLoading } = useQuery({
    queryKey: ['transcript', studentId],
    queryFn: () => studentService.getTranscript(studentId),
    enabled: !!studentId,
  })

  if (isLoading) return <Spin size="large" style={{ display: 'block', margin: '80px auto' }} />

  const gradeColumns = [
    { title: 'Code', dataIndex: 'moduleCode', key: 'moduleCode', width: 80 },
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    { title: 'CC', dataIndex: 'ccGrade', key: 'ccGrade', width: 70, render: (v: number) => v ?? '—' },
    { title: 'TP', dataIndex: 'tpGrade', key: 'tpGrade', width: 70, render: (v: number) => v ?? '—' },
    { title: 'EF', dataIndex: 'efGrade', key: 'efGrade', width: 70, render: (v: number) => v ?? '—' },
    { title: 'NF Normal', dataIndex: 'nfNormal', key: 'nfNormal', width: 90, render: (v: number) => v ?? '—' },
    { title: 'Rattrapage', dataIndex: 'retakeGrade', key: 'retakeGrade', width: 90, render: (v: number) => v ?? '—' },
    {
      title: 'NF Final', dataIndex: 'nfFinal', key: 'nfFinal', width: 90,
      render: (v: number) => {
        if (v == null) return '—'
        const color = v < 4 ? 'red' : v < 10 ? 'orange' : 'green'
        return <Tag color={color}>{v}</Tag>
      },
    },
  ]

  return (
    <div>
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate(-1)} style={{ marginBottom: 16 }}>
        Retour
      </Button>

      <Card style={{ marginBottom: 16 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
          <div>
            <Title level={4} style={{ margin: 0 }}>
              {data?.lastName} {data?.firstName}
            </Title>
            <Text type="secondary">CNE : {data?.studentCne}</Text><br />
            <Text type="secondary">Filière : {data?.departmentName} | Groupe : {data?.groupName}</Text><br />
            <Text type="secondary">Année académique : {data?.academicYearLabel}</Text>
          </div>
          <div style={{ textAlign: 'right' }}>
            <Statistic
              title="Moyenne Cumulative"
              value={data?.cumulativeAverage ?? '—'}
              suffix="/ 20"
              valueStyle={{ color: (data?.cumulativeAverage ?? 0) >= 10 ? '#52c41a' : '#ff4d4f' }}
            />
          </div>
        </div>
      </Card>

      {data?.semesters.map((sem: SemesterTranscript) => (
        <Card key={sem.semesterId} style={{ marginBottom: 16 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
            <Title level={5} style={{ margin: 0 }}>
              Semestre {sem.semesterNumber} — {sem.semesterName}
            </Title>
            <Row gutter={24} align="middle">
              <Col>
                <Statistic title="Moyenne" value={sem.semesterAverage ?? '—'} suffix="/ 20" />
              </Col>
              <Col>
                <Tag color={resultColor[sem.result ?? 'PENDING']} style={{ fontSize: 13 }}>
                  {sem.result ?? 'PENDING'}
                  {sem.isCompensated ? ' (Compensé)' : ''}
                </Tag>
              </Col>
              {(sem.deliberationStatus === 'VALIDATED' || sem.deliberationStatus === 'LOCKED') && (
                <Col>
                  <Button
                    size="small"
                    icon={<DownloadOutlined />}
                    onClick={async () => {
                      try {
                        await exportService.transcriptPdfBySemester(studentId, sem.semesterId)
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
          <Table
            dataSource={sem.grades}
            columns={gradeColumns}
            rowKey="id"
            pagination={false}
            size="small"
            rowClassName={(r: GradeInTranscript) =>
              r.nfFinal != null && r.nfFinal < 4
                ? 'ant-table-row-danger'
                : r.nfFinal != null && r.nfFinal < 10
                ? 'ant-table-row-warning'
                : ''
            }
          />
        </Card>
      ))}
    </div>
  )
}
