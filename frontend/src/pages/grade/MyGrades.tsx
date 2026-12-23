import { Table, Tag, Card, Typography, Spin, Alert } from 'antd'
import PageHeader from '@/components/common/PageHeader'
import { useQuery } from '@tanstack/react-query'
import { studentService } from '@/api/services/student.service'
import { gradeService } from '@/api/services/grade.service'
import { GradeStatus } from '@/types/enums'
import type { Grade } from '@/types/grade.types'

const { Title } = Typography

const statusColor: Record<GradeStatus, string> = {
  [GradeStatus.VALIDATED]: 'green',
  [GradeStatus.RETAKE]: 'orange',
  [GradeStatus.FAILED]: 'red',
}

export default function MyGrades() {
  const { data: myStudent, isLoading: loadingStudent, isError } = useQuery({
    queryKey: ['my-student'],
    queryFn: studentService.getMe,
  })

  const { data: grades = [], isLoading: loadingGrades } = useQuery({
    queryKey: ['my-grades', myStudent?.id],
    queryFn: () => gradeService.getByStudent(myStudent!.id),
    enabled: !!myStudent?.id,
  })

  const columns = [
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    { title: 'Code', dataIndex: 'moduleCode', key: 'moduleCode', width: 80 },
    { title: 'CC', dataIndex: 'ccGrade', key: 'ccGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'TP', dataIndex: 'tpGrade', key: 'tpGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'EF', dataIndex: 'efGrade', key: 'efGrade', width: 60, render: (v: number) => v ?? '—' },
    { title: 'NF Normal', dataIndex: 'nfNormal', key: 'nfNormal', width: 90, render: (v: number) => v ?? '—' },
    { title: 'Rattrapage', dataIndex: 'retakeGrade', key: 'retakeGrade', width: 90, render: (v: number) => v ?? '—' },
    {
      title: 'NF Final', dataIndex: 'nfFinal', key: 'nfFinal', width: 90,
      render: (v: number) =>
        v != null ? <Tag color={v < 4 ? 'red' : v < 10 ? 'orange' : 'green'}>{v}</Tag> : '—',
    },
    {
      title: 'Statut', dataIndex: 'status', key: 'status', width: 100,
      render: (v: GradeStatus) => v ? <Tag color={statusColor[v]}>{v}</Tag> : '—',
    },
  ]

  if (loadingStudent) return <Spin size="large" style={{ display: 'block', margin: '80px auto' }} />

  if (isError) return (
    <Alert
      type="error"
      message="Impossible de charger vos notes"
      description="Votre compte n'est peut-être pas encore lié à un dossier étudiant."
      style={{ maxWidth: 500, margin: '40px auto' }}
    />
  )

  return (
    <Card>
      <PageHeader title="Mes Notes" />
      <Table
        dataSource={grades as Grade[]}
        columns={columns}
        rowKey="id"
        loading={loadingGrades}
        pagination={false}
        size="small"
      />
    </Card>
  )
}
