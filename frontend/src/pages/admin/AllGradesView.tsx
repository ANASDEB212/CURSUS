import { Card, Table, Tag, Typography, Select, Space, Empty, Statistic, Row, Col, Popconfirm, Button, App, Input } from 'antd'
import { DeleteOutlined, SearchOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, useMemo } from 'react'
import { gradeService } from '@/api/services/grade.service'
import { groupService } from '@/api/services/group.service'
import { GradeStatus, Role } from '@/types/enums'
import type { Grade } from '@/types/grade.types'
import { useAuth } from '@/contexts/AuthContext'
import { useMyDepartment } from '@/hooks/useMyDepartment'

const { Title } = Typography

const statusColor: Record<GradeStatus, string> = {
  [GradeStatus.VALIDATED]: 'green',
  [GradeStatus.RETAKE]: 'orange',
  [GradeStatus.FAILED]: 'red',
}

const statusLabel: Record<GradeStatus, string> = {
  [GradeStatus.VALIDATED]: 'Validé',
  [GradeStatus.RETAKE]: 'Rattrapage',
  [GradeStatus.FAILED]: 'Échoué',
}

const fmt = (v?: number | null) => (v != null ? Number(v).toFixed(2) : '—')

export default function AllGradesView() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const { user } = useAuth()
  const { isHead, myDepartment } = useMyDepartment()
  const isAdmin = user?.role === Role.ROLE_ADMIN
  const myDeptId = myDepartment?.id ?? null

  const [groupId, setGroupId] = useState<number | null>(null)
  const [moduleFilter, setModuleFilter] = useState<number | null>(null)
  const [search, setSearch] = useState('')

  const deleteMutation = useMutation({
    mutationFn: gradeService.deleteGrade,
    onSuccess: () => {
      message.success('Note supprimée')
      qc.invalidateQueries({ queryKey: ['grades-group', groupId] })
    },
    onError: (err: any) => message.error(err?.response?.data?.message ?? 'Erreur lors de la suppression'),
  })

  const deleteModuleMutation = useMutation({
    mutationFn: ({ gId, mId }: { gId: number; mId: number }) =>
      gradeService.deleteByGroupAndModule(gId, mId),
    onSuccess: (_, vars) => {
      message.success('Toutes les notes du module supprimées')
      setModuleFilter(null)
      qc.invalidateQueries({ queryKey: ['grades-group', vars.gId] })
    },
    onError: (err: any) => message.error(err?.response?.data?.message ?? 'Erreur lors de la suppression'),
  })

  const { data: groups = [] } = useQuery({
    queryKey: ['groups', myDeptId],
    queryFn: () => isAdmin ? groupService.getAll() : groupService.getByDepartment(myDeptId!),
    enabled: isAdmin || !!myDeptId,
  })

  const { data: grades = [], isFetching } = useQuery({
    queryKey: ['grades-group', groupId],
    queryFn: () => gradeService.getByGroup(groupId!),
    enabled: !!groupId,
  })

  const moduleOptions = useMemo(() => {
    const seen = new Map<number, string>()
    grades.forEach((g) => seen.set(g.moduleId, `${g.moduleName} (${g.moduleCode})`))
    return Array.from(seen.entries()).map(([id, label]) => ({ value: id, label }))
  }, [grades])

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return grades.filter((g) => {
      if (moduleFilter && g.moduleId !== moduleFilter) return false
      if (!q) return true
      return (
        g.studentName?.toLowerCase().includes(q) ||
        g.studentCne?.toLowerCase().includes(q) ||
        g.moduleName?.toLowerCase().includes(q) ||
        g.moduleCode?.toLowerCase().includes(q)
      )
    })
  }, [grades, moduleFilter, search])

  const stats = useMemo(() => ({
    total: filtered.length,
    validated: filtered.filter((g) => g.status === GradeStatus.VALIDATED).length,
    retake: filtered.filter((g) => g.status === GradeStatus.RETAKE).length,
    failed: filtered.filter((g) => g.status === GradeStatus.FAILED).length,
  }), [filtered])

  const groupOptions = groups.map((g) => ({
    value: g.id,
    label: g.departmentName ? `${g.name} — ${g.departmentName}` : g.name,
  }))

  const columns = [
    { title: 'Étudiant', dataIndex: 'studentName', key: 'studentName', sorter: (a: Grade, b: Grade) => (a.studentName ?? '').localeCompare(b.studentName ?? '') },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne' },
    {
      title: 'Module',
      key: 'module',
      render: (_: unknown, r: Grade) => (
        <Space size={4}>
          <Tag>{r.moduleCode}</Tag>
          {r.moduleName}
        </Space>
      ),
      sorter: (a: Grade, b: Grade) => a.moduleName.localeCompare(b.moduleName),
    },
    { title: 'CC', dataIndex: 'ccGrade', key: 'ccGrade', render: fmt, align: 'center' as const },
    { title: 'TP', dataIndex: 'tpGrade', key: 'tpGrade', render: fmt, align: 'center' as const },
    { title: 'EF', dataIndex: 'efGrade', key: 'efGrade', render: fmt, align: 'center' as const },
    { title: 'NF Normal', dataIndex: 'nfNormal', key: 'nfNormal', render: fmt, align: 'center' as const },
    { title: 'Rattrapage', dataIndex: 'retakeGrade', key: 'retakeGrade', render: fmt, align: 'center' as const },
    { title: 'NF Final', dataIndex: 'nfFinal', key: 'nfFinal', render: (v?: number) => <strong>{fmt(v)}</strong>, align: 'center' as const },
    {
      title: 'Statut',
      dataIndex: 'status',
      key: 'status',
      align: 'center' as const,
      render: (s: GradeStatus) =>
        s ? <Tag color={statusColor[s]}>{statusLabel[s]}</Tag> : '—',
      filters: Object.values(GradeStatus).map((s) => ({ text: statusLabel[s], value: s })),
      onFilter: (value: unknown, r: Grade) => r.status === value,
    },
    {
      title: 'Actions',
      key: 'actions',
      align: 'center' as const,
      render: (_: unknown, r: Grade) => (
        <Popconfirm
          title="Supprimer cette note ?"
          description={`${r.studentName} — ${r.moduleName}`}
          onConfirm={() => deleteMutation.mutate(r.id)}
          okText="Supprimer"
          okButtonProps={{ danger: true }}
          cancelText="Annuler"
        >
          <Button
            type="text"
            danger
            icon={<DeleteOutlined />}
            loading={deleteMutation.isPending && deleteMutation.variables === r.id}
            size="small"
          />
        </Popconfirm>
      ),
    },
  ]

  return (
    <div>
      <PageHeader title="Consultation des Notes" />

      <Card style={{ marginBottom: 16 }}>
        <Space size={12} wrap>
          <Select
            style={{ width: 280 }}
            placeholder="Sélectionner un groupe"
            options={groupOptions}
            value={groupId}
            onChange={(v) => { setGroupId(v); setModuleFilter(null); setSearch('') }}
            showSearch
            filterOption={(input, opt) => (opt?.label ?? '').toLowerCase().includes(input.toLowerCase())}
            allowClear
            onClear={() => { setGroupId(null); setModuleFilter(null); setSearch('') }}
          />
          {grades.length > 0 && (
            <Input
              style={{ width: 240 }}
              placeholder="Rechercher étudiant, CNE, module..."
              prefix={<SearchOutlined />}
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              allowClear
            />
          )}
          {grades.length > 0 && (
            <Select
              style={{ width: 260 }}
              placeholder="Filtrer par module"
              options={moduleOptions}
              value={moduleFilter}
              onChange={setModuleFilter}
              allowClear
              onClear={() => setModuleFilter(null)}
            />
          )}
          {groupId && moduleFilter && (
            <Popconfirm
              title="Supprimer toutes les notes de ce module ?"
              description={`${filtered.length} note(s) seront supprimées définitivement.`}
              onConfirm={() => deleteModuleMutation.mutate({ gId: groupId, mId: moduleFilter })}
              okText="Supprimer tout"
              okButtonProps={{ danger: true }}
              cancelText="Annuler"
            >
              <Button
                danger
                icon={<DeleteOutlined />}
                loading={deleteModuleMutation.isPending}
              >
                Supprimer toutes les notes du module
              </Button>
            </Popconfirm>
          )}
        </Space>
      </Card>

      {groupId && grades.length > 0 && (
        <Row gutter={12} style={{ marginBottom: 16 }}>
          <Col><Card size="small"><Statistic title="Total" value={stats.total} /></Card></Col>
          <Col><Card size="small"><Statistic title="Validés" value={stats.validated} valueStyle={{ color: '#3f8600' }} /></Card></Col>
          <Col><Card size="small"><Statistic title="Rattrapage" value={stats.retake} valueStyle={{ color: '#d46b08' }} /></Card></Col>
          <Col><Card size="small"><Statistic title="Échoués" value={stats.failed} valueStyle={{ color: '#cf1322' }} /></Card></Col>
        </Row>
      )}

      {!groupId ? (
        <Card><Empty description="Sélectionnez un groupe pour consulter les notes" /></Card>
      ) : (
        <Card>
          <Table
            dataSource={filtered}
            columns={columns}
            rowKey="id"
            loading={isFetching}
            size="small"
            pagination={{ pageSize: 20, showSizeChanger: true, showTotal: (t) => `${t} note(s)` }}
            locale={{ emptyText: 'Aucune note pour ce groupe' }}
          />
        </Card>
      )}
    </div>
  )
}
