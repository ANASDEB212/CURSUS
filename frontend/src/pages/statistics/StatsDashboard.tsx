import { Alert, Card, Col, Row, Statistic, Typography, Select, Spin } from 'antd'
import { LockOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { statsService } from '@/api/services/stats.service'
import { departmentService } from '@/api/services/department.service'

const { Title } = Typography

export default function StatsDashboard() {
  const [deptId, setDeptId] = useState<number | null>(null)

  const { data: departments = [] } = useQuery({
    queryKey: ['departments'],
    queryFn: departmentService.getAll,
  })

  const { data: stats, isLoading, isError, error } = useQuery({
    queryKey: ['dept-stats', deptId],
    queryFn: () => statsService.getDepartmentStats(deptId!),
    enabled: !!deptId,
    retry: false,
  })

  const blockedMsg = isError
    ? ((error as any)?.response?.data?.message ?? 'Statistiques non disponibles')
    : null

  return (
    <div>
      <PageHeader title="Statistiques" />

      <Select
        placeholder="Sélectionner une filière..."
        style={{ width: 320, marginBottom: 24 }}
        onChange={(v) => setDeptId(Number(v))}
        allowClear
      >
        {departments.map((d) => (
          <Select.Option key={d.id} value={d.id}>{d.code} — {d.name}</Select.Option>
        ))}
      </Select>

      {isLoading && <Spin size="large" style={{ display: 'block', margin: '40px auto' }} />}

      {blockedMsg && (
        <Alert
          type="warning"
          icon={<LockOutlined />}
          showIcon
          message="Statistiques non disponibles"
          description={blockedMsg}
        />
      )}

      {!deptId && !isLoading && (
        <div style={{ textAlign: 'center', padding: '40px 0', color: '#aaa' }}>
          Sélectionnez une filière pour afficher les statistiques.
        </div>
      )}

      {stats && (
        <>
          <Row gutter={[16, 16]}>
            <Col xs={24} sm={12} lg={6}>
              <Card>
                <Statistic title="Étudiants inscrits" value={stats.totalStudents} />
              </Card>
            </Col>
            <Col xs={24} sm={12} lg={6}>
              <Card>
                <Statistic title="Modules" value={stats.totalModules} />
              </Card>
            </Col>
            <Col xs={24} sm={12} lg={6}>
              <Card>
                <Statistic
                  title="Taux de réussite"
                  value={stats.successRate}
                  suffix="%"
                  precision={1}
                  valueStyle={{ color: stats.successRate >= 50 ? '#52c41a' : '#ff4d4f' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={12} lg={6}>
              <Card>
                <Statistic
                  title="Moyenne générale"
                  value={stats.overallAverageGrade}
                  suffix="/ 20"
                  precision={2}
                />
              </Card>
            </Col>
          </Row>

          <Row gutter={[16, 16]} style={{ marginTop: 16 }}>
            <Col xs={24} sm={8}>
              <Card>
                <Statistic
                  title="Validés"
                  value={stats.deliberationsValidated}
                  valueStyle={{ color: '#52c41a' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={8}>
              <Card>
                <Statistic
                  title="Compensés"
                  value={stats.deliberationsCompensated}
                  valueStyle={{ color: '#faad14' }}
                />
              </Card>
            </Col>
            <Col xs={24} sm={8}>
              <Card>
                <Statistic
                  title="Échoués"
                  value={stats.deliberationsFailed}
                  valueStyle={{ color: '#ff4d4f' }}
                />
              </Card>
            </Col>
          </Row>
        </>
      )}
    </div>
  )
}
