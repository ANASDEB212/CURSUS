import { Alert, Card, Table, Tag, Typography, Select, Button, Space } from 'antd'
import { DownloadOutlined, LockOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { statsService } from '@/api/services/stats.service'
import { departmentService } from '@/api/services/department.service'
import { semesterService } from '@/api/services/semester.service'
import { exportService } from '@/api/services/export.service'
import { DeliberationResult } from '@/types/enums'

const { Title } = Typography

const resultColor: Record<string, string> = {
  VALIDATED: 'green', COMPENSATED: 'orange', FAILED: 'red',
}

export default function RankingPage() {
  const [deptId, setDeptId] = useState<number | null>(null)
  const [semId, setSemId] = useState<number | null>(null)

  const { data: departments = [] } = useQuery({
    queryKey: ['departments'],
    queryFn: departmentService.getAll,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const selectedDept = departments.find((d) => d.id === deptId)
  const filteredSemesters = selectedDept
    ? semesters.filter((s) => s.academicYearId === selectedDept.academicYearId)
    : semesters

  const { data: ranking = [], isLoading, isError, error } = useQuery({
    queryKey: ['ranking', deptId, semId],
    queryFn: () => statsService.getRankingByDepartment(deptId!, semId!),
    enabled: !!deptId && !!semId,
    retry: false,
  })

  const blockedMsg = isError
    ? ((error as any)?.response?.data?.message ?? 'Classement non disponible')
    : null

  const columns = [
    {
      title: 'Rang', dataIndex: 'rank', key: 'rank', width: 70,
      render: (v: number) => <strong>#{v}</strong>,
    },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne', width: 120 },
    { title: 'Nom & Prénom', dataIndex: 'studentName', key: 'studentName' },
    { title: 'Groupe', dataIndex: 'groupName', key: 'groupName' },
    {
      title: 'Moyenne', dataIndex: 'semesterAverage', key: 'semesterAverage', width: 110,
      render: (v: number) =>
        v != null ? <Tag color={v >= 10 ? 'green' : 'red'}>{v} / 20</Tag> : '—',
    },
    {
      title: 'Résultat', dataIndex: 'result', key: 'result', width: 130,
      render: (v: DeliberationResult) => v ? <Tag color={resultColor[v]}>{v}</Tag> : '—',
    },
    {
      title: 'Compensé', key: 'isCompensated', width: 100,
      render: (_: unknown, r: any) =>
        r.result === DeliberationResult.COMPENSATED
          ? <Tag color="orange">OUI</Tag>
          : <Tag>NON</Tag>,
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Classement"
        extra={deptId && semId && ranking.length > 0 ? (
          <Button icon={<DownloadOutlined />} onClick={() => exportService.rankingExcel(deptId, semId)}>Exporter Excel</Button>
        ) : undefined}
      />

      <Space style={{ marginBottom: 16 }} wrap>
        <Select
          placeholder="Filière..."
          style={{ width: 260 }}
          onChange={(v) => { setDeptId(v != null ? Number(v) : null); setSemId(null) }}
          allowClear
        >
          {departments.map((d) => (
            <Select.Option key={d.id} value={d.id}>{d.code} — {d.name}</Select.Option>
          ))}
        </Select>

        <Select
          placeholder="Semestre..."
          style={{ width: 220 }}
          value={semId ?? undefined}
          onChange={(v) => setSemId(v != null ? Number(v) : null)}
          disabled={!deptId}
          allowClear
        >
          {filteredSemesters.map((s) => (
            <Select.Option key={s.id} value={s.id}>{s.name}</Select.Option>
          ))}
        </Select>
      </Space>

      {blockedMsg && (
        <Alert
          type="warning"
          icon={<LockOutlined />}
          showIcon
          message="Classement non disponible"
          description={blockedMsg}
          style={{ marginBottom: 16 }}
        />
      )}

      {!deptId || !semId ? (
        <div style={{ textAlign: 'center', padding: '40px 0', color: '#aaa' }}>
          Sélectionnez une filière et un semestre pour afficher le classement.
        </div>
      ) : (
        <Table
          dataSource={ranking}
          columns={columns}
          rowKey="studentId"
          loading={isLoading}
          pagination={{ pageSize: 20 }}
          size="small"
        />
      )}
    </Card>
  )
}
