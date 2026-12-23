import {
  Card, Table, Tag, Typography, Select, Button, Space, App,
  Upload, Modal, Form, InputNumber, Alert, List, Input,
  Popconfirm, Row, Col, Statistic, Empty,
} from 'antd'
import {
  UploadOutlined, DownloadOutlined, EditOutlined,
  DeleteOutlined, SearchOutlined,
} from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, useMemo } from 'react'
import dayjs from 'dayjs'
import { gradeService } from '@/api/services/grade.service'
import { moduleService } from '@/api/services/module.service'
import { groupService } from '@/api/services/group.service'
import { teacherService } from '@/api/services/teacher.service'
import { gradePeriodService } from '@/api/services/gradePeriod.service'
import { GradeStatus, GradePeriodType, Role } from '@/types/enums'
import type { Grade } from '@/types/grade.types'
import type { GradePeriod } from '@/types/gradePeriod.types'
import type { TeacherModuleAssignment } from '@/types/teacher.types'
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

// eslint-disable-next-line @typescript-eslint/no-explicit-any
const gradeColumns = (extraActions?: (r: Grade) => any) => [
  {
    title: 'Étudiant', dataIndex: 'studentName', key: 'studentName',
    sorter: (a: Grade, b: Grade) => (a.studentName ?? '').localeCompare(b.studentName ?? ''),
  },
  { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne' },
  {
    title: 'Module', key: 'module',
    render: (_: unknown, r: Grade) => (
      <Space size={4}><Tag>{r.moduleCode}</Tag>{r.moduleName}</Space>
    ),
    sorter: (a: Grade, b: Grade) => a.moduleName.localeCompare(b.moduleName),
  },
  { title: 'CC', dataIndex: 'ccGrade', key: 'ccGrade', render: fmt, align: 'center' as const },
  { title: 'TP', dataIndex: 'tpGrade', key: 'tpGrade', render: fmt, align: 'center' as const },
  { title: 'EF', dataIndex: 'efGrade', key: 'efGrade', render: fmt, align: 'center' as const },
  { title: 'NF Normal', dataIndex: 'nfNormal', key: 'nfNormal', render: fmt, align: 'center' as const },
  { title: 'Rattrapage', dataIndex: 'retakeGrade', key: 'retakeGrade', render: fmt, align: 'center' as const },
  {
    title: 'NF Final', dataIndex: 'nfFinal', key: 'nfFinal', align: 'center' as const,
    render: (v?: number) => <strong>{fmt(v)}</strong>,
  },
  {
    title: 'Statut', dataIndex: 'status', key: 'status', align: 'center' as const,
    render: (s: GradeStatus) => s ? <Tag color={statusColor[s]}>{statusLabel[s]}</Tag> : '—',
    filters: Object.values(GradeStatus).map((s) => ({ text: statusLabel[s], value: s })),
    onFilter: (value: unknown, r: Grade) => r.status === value,
  },
  ...(extraActions ? [{
    title: '', key: 'actions', width: 60,
    render: (_: unknown, r: Grade) => extraActions(r),
  }] : []),
]

// ─── Vue admin : consultation par groupe ──────────────────────────────────────
function AdminGradeView() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [groupId, setGroupId] = useState<number | null>(null)
  const [moduleFilter, setModuleFilter] = useState<number | null>(null)
  const [search, setSearch] = useState('')

  const { data: groups = [] } = useQuery({
    queryKey: ['groups'],
    queryFn: groupService.getAll,
  })

  const { data: grades = [], isFetching } = useQuery({
    queryKey: ['grades-group', groupId],
    queryFn: () => gradeService.getByGroup(groupId!),
    enabled: !!groupId,
  })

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

  const columns = gradeColumns((r) => (
    <Popconfirm
      title="Supprimer cette note ?"
      description={`${r.studentName} — ${r.moduleName}`}
      onConfirm={() => deleteMutation.mutate(r.id)}
      okText="Supprimer" okButtonProps={{ danger: true }} cancelText="Annuler"
    >
      <Button type="text" danger icon={<DeleteOutlined />}
        loading={deleteMutation.isPending && deleteMutation.variables === r.id}
        size="small" />
    </Popconfirm>
  ))

  return (
    <div>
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
              okText="Supprimer tout" okButtonProps={{ danger: true }} cancelText="Annuler"
            >
              <Button danger icon={<DeleteOutlined />} loading={deleteModuleMutation.isPending}>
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

// ─── Vue chef de filière : groupes du département, édition optionnelle ────────
function HeadGradeView({
  deptId,
  assignedModuleIds,
  onEdit,
}: {
  deptId: number
  assignedModuleIds: Set<number>
  onEdit?: (grade: Grade) => void
}) {
  const [groupId, setGroupId] = useState<number | null>(null)
  const [moduleFilter, setModuleFilter] = useState<number | null>(null)
  const [search, setSearch] = useState('')

  const { data: groups = [] } = useQuery({
    queryKey: ['groups', deptId],
    queryFn: () => groupService.getByDepartment(deptId),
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

  const canEdit = onEdit != null && assignedModuleIds.size > 0

  const columns = gradeColumns(canEdit ? (r) =>
    assignedModuleIds.has(r.moduleId)
      ? <Button size="small" icon={<EditOutlined />} onClick={() => onEdit!(r)} />
      : null
  : undefined)

  return (
    <div>
      <Card style={{ marginBottom: 16 }}>
        <Space size={12} wrap>
          <Select
            style={{ width: 260 }}
            placeholder="Sélectionner un groupe"
            options={groups.map((g) => ({ value: g.id, label: g.name }))}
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
              style={{ width: 240 }}
              placeholder="Filtrer par module"
              options={moduleOptions}
              value={moduleFilter}
              onChange={setModuleFilter}
              allowClear
              onClear={() => setModuleFilter(null)}
            />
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

// ─── Vue enseignant : groupes affectés, lecture/édition selon période de saisie
function TeacherGradeView({
  assignments,
  editableModuleIds,
  viewableModuleIds,
  retakeableModuleIds,
  onEdit,
  onRetake,
}: {
  assignments: TeacherModuleAssignment[]
  editableModuleIds: Set<number>
  viewableModuleIds: Set<number>
  retakeableModuleIds: Set<number>
  onEdit: (grade: Grade) => void
  onRetake: (grade: Grade) => void
}) {
  const [groupId, setGroupId] = useState<number | null>(null)
  const [moduleFilter, setModuleFilter] = useState<number | null>(null)
  const [search, setSearch] = useState('')

  const allTeacherModuleIds = useMemo(() => new Set(assignments.map((a) => a.moduleId)), [assignments])

  const groups = useMemo(
    () => [...new Map(assignments.map((a) => [a.groupId, { id: a.groupId, name: a.groupName }])).values()],
    [assignments]
  )

  const { data: grades = [], isFetching } = useQuery({
    queryKey: ['grades-group', groupId],
    queryFn: () => gradeService.getByGroup(groupId!),
    enabled: !!groupId,
  })

  // Only show grades for teacher's modules that have a started grade period
  const myGrades = useMemo(
    () => grades.filter((g) => allTeacherModuleIds.has(g.moduleId) && viewableModuleIds.has(g.moduleId)),
    [grades, allTeacherModuleIds, viewableModuleIds]
  )

  const moduleOptions = useMemo(() => {
    const seen = new Map<number, string>()
    myGrades.forEach((g) => seen.set(g.moduleId, `${g.moduleName} (${g.moduleCode})`))
    return Array.from(seen.entries()).map(([id, label]) => ({ value: id, label }))
  }, [myGrades])

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase()
    return myGrades.filter((g) => {
      if (moduleFilter && g.moduleId !== moduleFilter) return false
      if (!q) return true
      return (
        g.studentName?.toLowerCase().includes(q) ||
        g.studentCne?.toLowerCase().includes(q) ||
        g.moduleName?.toLowerCase().includes(q) ||
        g.moduleCode?.toLowerCase().includes(q)
      )
    })
  }, [myGrades, moduleFilter, search])

  const stats = useMemo(() => ({
    total: filtered.length,
    validated: filtered.filter((g) => g.status === GradeStatus.VALIDATED).length,
    retake: filtered.filter((g) => g.status === GradeStatus.RETAKE).length,
    failed: filtered.filter((g) => g.status === GradeStatus.FAILED).length,
  }), [filtered])

  const hasActions = editableModuleIds.size > 0 || retakeableModuleIds.size > 0

  const columns = gradeColumns(hasActions ? (r) => {
    const canEdit = editableModuleIds.has(r.moduleId)
    const canRetake = retakeableModuleIds.has(r.moduleId)
      && r.status === GradeStatus.RETAKE
    if (!canEdit && !canRetake) return null
    return (
      <Space size={4}>
        {canEdit && <Button size="small" icon={<EditOutlined />} onClick={() => onEdit(r)} />}
        {canRetake && (
          <Button size="small" type="primary" onClick={() => onRetake(r)}>Ratt.</Button>
        )}
      </Space>
    )
  } : undefined)

  // True only when NONE of the teacher's modules in this group have a started period
  const groupHasNoPeriod = groupId != null && !isFetching &&
    !assignments.some((a) => a.groupId === groupId && viewableModuleIds.has(a.moduleId))

  return (
    <div>
      <Card style={{ marginBottom: 16 }}>
        <Space size={12} wrap>
          <Select
            style={{ width: 260 }}
            placeholder="Sélectionner un groupe"
            options={groups.map((g) => ({ value: g.id, label: g.name }))}
            value={groupId}
            onChange={(v) => { setGroupId(v); setModuleFilter(null); setSearch('') }}
            showSearch
            filterOption={(input, opt) => (opt?.label ?? '').toLowerCase().includes(input.toLowerCase())}
            allowClear
            onClear={() => { setGroupId(null); setModuleFilter(null); setSearch('') }}
          />
          {myGrades.length > 0 && (
            <Input
              style={{ width: 240 }}
              placeholder="Rechercher étudiant, CNE, module..."
              prefix={<SearchOutlined />}
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              allowClear
            />
          )}
          {myGrades.length > 0 && (
            <Select
              style={{ width: 240 }}
              placeholder="Filtrer par module"
              options={moduleOptions}
              value={moduleFilter}
              onChange={setModuleFilter}
              allowClear
              onClear={() => setModuleFilter(null)}
            />
          )}
        </Space>
      </Card>

      {groupId && myGrades.length > 0 && (
        <Row gutter={12} style={{ marginBottom: 16 }}>
          <Col><Card size="small"><Statistic title="Total" value={stats.total} /></Card></Col>
          <Col><Card size="small"><Statistic title="Validés" value={stats.validated} valueStyle={{ color: '#3f8600' }} /></Card></Col>
          <Col><Card size="small"><Statistic title="Rattrapage" value={stats.retake} valueStyle={{ color: '#d46b08' }} /></Card></Col>
          <Col><Card size="small"><Statistic title="Échoués" value={stats.failed} valueStyle={{ color: '#cf1322' }} /></Card></Col>
        </Row>
      )}

      {!groupId ? (
        <Card><Empty description="Sélectionnez un groupe pour consulter les notes" /></Card>
      ) : groupHasNoPeriod ? (
        <Card>
          <Alert
            type="info"
            showIcon
            message="Période de saisie non démarrée"
            description="Aucune période de saisie n'est active pour vos modules dans ce groupe."
          />
        </Card>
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

// ─── Composant principal ──────────────────────────────────────────────────────
export default function GradeManagement() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const { user } = useAuth()
  const isAdmin = user?.role === Role.ROLE_ADMIN
  const isTeacher = user?.role === Role.ROLE_TEACHER
  const { isHead, myDepartment } = useMyDepartment()
  const myDeptId = myDepartment?.id ?? null

  const [importModuleId, setImportModuleId] = useState<number | null>(null)
  const [importGroupId, setImportGroupId] = useState<number | null>(null)
  const [importErrors, setImportErrors] = useState<string[]>([])
  const [editModal, setEditModal] = useState<{ open: boolean; grade: Grade | null }>({ open: false, grade: null })
  const [retakeModal, setRetakeModal] = useState<{ open: boolean; grade: Grade | null }>({ open: false, grade: null })
  const [form] = Form.useForm()
  const [retakeForm] = Form.useForm()

  const { data: allModules = [] } = useQuery({
    queryKey: ['modules', myDeptId],
    queryFn: () => myDeptId ? moduleService.getByDepartment(myDeptId) : moduleService.getAll(),
    enabled: !isAdmin && !isTeacher && (!isHead || !!myDeptId),
  })

  const { data: allGroups = [] } = useQuery({
    queryKey: ['groups', myDeptId],
    queryFn: () => myDeptId ? groupService.getByDepartment(myDeptId) : groupService.getAll(),
    enabled: !isAdmin && !isTeacher && (!isHead || !!myDeptId),
  })

  const { data: myAssignments = [], isLoading: assignmentsLoading } = useQuery({
    queryKey: ['my-modules'],
    queryFn: teacherService.getMyModules,
    enabled: isTeacher || isHead,
  })

  // All periods (ROLE_TEACHER auth added to backend) — for viewability
  const { data: allGradePeriods = [] } = useQuery({
    queryKey: ['grade-periods'],
    queryFn: gradePeriodService.getAll,
    enabled: isTeacher,
  })

  // Active periods — no auth restriction, used for edit/import gating
  const { data: activePeriods = [] } = useQuery({
    queryKey: ['grade-periods-active'],
    queryFn: gradePeriodService.getActive,
    enabled: isTeacher,
  })

  // ── Période de saisie : accès par module (enseignant) ──────────────────────
  const moduleSemesterMap = useMemo(
    () => new Map(myAssignments.map((a) => [a.moduleId, a.semesterId ?? null])),
    [myAssignments]
  )

  const now = dayjs()

  // Viewable = a period for the module's semester has started (even expired)
  // Falls back to "any started period" when semesterId is not yet available from backend
  const viewableModuleIds = useMemo(() => {
    const periods = allGradePeriods as GradePeriod[]
    const s = new Set<number>()
    moduleSemesterMap.forEach((semId, moduleId) => {
      const started = semId != null
        ? periods.some((p) => p.semesterId === semId && now.isAfter(dayjs(p.openDate)))
        : periods.some((p) => now.isAfter(dayjs(p.openDate)))
      if (started) s.add(moduleId)
    })
    return s
  }, [moduleSemesterMap, allGradePeriods])

  // Editable = an active NORMAL period exists for the module's semester (CC/TP/EF only)
  const editableModuleIds = useMemo(() => {
    const active = activePeriods as GradePeriod[]
    if (active.length === 0) return new Set<number>()
    const s = new Set<number>()
    moduleSemesterMap.forEach((semId, moduleId) => {
      const canEdit = semId != null
        ? active.some((p) => p.semesterId === semId && p.type === GradePeriodType.NORMAL)
        : true
      if (canEdit) s.add(moduleId)
    })
    return s
  }, [moduleSemesterMap, activePeriods])

  // Retakeable = an active RETAKE period exists for the module's semester
  const retakeableModuleIds = useMemo(() => {
    const active = activePeriods as GradePeriod[]
    const s = new Set<number>()
    moduleSemesterMap.forEach((semId, moduleId) => {
      const canRetake = semId != null
        ? active.some((p) => p.semesterId === semId && p.type === GradePeriodType.RETAKE)
        : false
      if (canRetake) s.add(moduleId)
    })
    return s
  }, [moduleSemesterMap, activePeriods])

  // ── Import helpers ─────────────────────────────────────────────────────────
  const hasAssignments = isTeacher || (isHead && myAssignments.length > 0)

  const modules = hasAssignments
    ? [...new Map(myAssignments.map((a) => [a.moduleId, { id: a.moduleId, name: a.moduleName, code: a.moduleCode }])).values()]
    : allModules

  const editableImportModules = isTeacher
    ? modules.filter((m) => editableModuleIds.has(m.id))
    : modules

  const groups = hasAssignments
    ? [...new Map(
        myAssignments
          .filter((a) => !importModuleId || a.moduleId === importModuleId)
          .map((a) => [a.groupId, { id: a.groupId, name: a.groupName }])
      ).values()]
    : allGroups

  const invalidatePeriods = () => {
    qc.invalidateQueries({ queryKey: ['grade-periods-active'] })
    qc.invalidateQueries({ queryKey: ['grade-periods'] })
  }

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<Grade> }) =>
      gradeService.update(id, data),
    onSuccess: () => {
      message.success('Note mise à jour')
      qc.invalidateQueries({ queryKey: ['grades-group'] })
      setEditModal({ open: false, grade: null })
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la mise à jour'
      message.error(msg)
      if (err?.response?.status === 403) {
        setEditModal({ open: false, grade: null })
        invalidatePeriods()
      }
    },
  })

  const retakeMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: { retakeGrade: number } }) =>
      gradeService.retake(id, data),
    onSuccess: () => {
      message.success('Note de rattrapage enregistrée')
      qc.invalidateQueries({ queryKey: ['grades-group'] })
      setRetakeModal({ open: false, grade: null })
      retakeForm.resetFields()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la saisie du rattrapage'
      message.error(msg)
      if (err?.response?.status === 403) {
        setRetakeModal({ open: false, grade: null })
        retakeForm.resetFields()
        invalidatePeriods()
      }
    },
  })

  const importMutation = useMutation({
    mutationFn: ({ file, moduleId, groupId }: { file: File; moduleId: number; groupId: number }) =>
      gradeService.importExcel(file, moduleId, groupId) as Promise<{
        totalRows: number; importedRows: number; errorRows: number; errors: string[]
      }>,
    onSuccess: (result) => {
      setImportErrors(result.errors ?? [])
      if (result.errorRows === 0) {
        message.success(`Import réussi — ${result.importedRows} note(s) importée(s)`)
      } else if (result.importedRows > 0) {
        message.warning(`Import partiel — ${result.importedRows}/${result.totalRows} importée(s), ${result.errorRows} erreur(s)`)
      } else {
        message.error(`Import échoué — ${result.errorRows} erreur(s) sur ${result.totalRows} ligne(s)`)
      }
      qc.invalidateQueries({ queryKey: ['grades-group'] })
    },
    onError: (err: any) => {
      setImportErrors([])
      if (err?.response?.status === 403) {
        message.warning("La période de saisie est actuellement fermée. L'import sera disponible dès l'ouverture d'une nouvelle période.")
      } else {
        message.error(err?.response?.data?.message ?? "Erreur lors de l'import")
      }
    },
  })

  const handleImport = (file: File) => {
    if (!importModuleId || !importGroupId) {
      message.warning("Sélectionnez un module et un groupe avant d'importer")
      return false
    }
    setImportErrors([])
    importMutation.mutate({ file, moduleId: importModuleId, groupId: importGroupId })
    return false
  }

  const handleDownloadTemplate = async () => {
    if (!importModuleId || !importGroupId) {
      message.warning('Sélectionnez un module et un groupe')
      return
    }
    const blob = await gradeService.downloadTemplate(importModuleId, importGroupId)
    const url = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = 'template_notes.xlsx'
    a.click()
    window.URL.revokeObjectURL(url)
  }

  const openEdit = (grade: Grade) => {
    form.setFieldsValue({ ccGrade: grade.ccGrade, tpGrade: grade.tpGrade, efGrade: grade.efGrade })
    setEditModal({ open: true, grade })
  }

  const openRetake = (grade: Grade) => {
    retakeForm.setFieldsValue({ retakeGrade: grade.retakeGrade ?? undefined })
    setRetakeModal({ open: true, grade })
  }

  const editModal$ = (
    <Modal
      open={editModal.open}
      title={`Modifier : ${editModal.grade?.moduleName ?? ''}`}
      onCancel={() => setEditModal({ open: false, grade: null })}
      onOk={() => form.submit()}
      okText="Enregistrer"
      confirmLoading={updateMutation.isPending}
    >
      <Form
        form={form}
        layout="vertical"
        style={{ marginTop: 16 }}
        onFinish={(values) => {
          if (!editModal.grade) return
          updateMutation.mutate({ id: editModal.grade.id, data: values })
        }}
      >
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 12 }}>
          <Form.Item name="ccGrade" label="CC">
            <InputNumber min={0} max={20} step={0.25} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="tpGrade" label="TP">
            <InputNumber
              min={0} max={20} step={0.25} style={{ width: '100%' }}
              disabled={!editModal.grade?.hasTp}
              placeholder={!editModal.grade?.hasTp ? 'Sans TP' : undefined}
            />
          </Form.Item>
          <Form.Item name="efGrade" label="EF">
            <InputNumber min={0} max={20} step={0.25} style={{ width: '100%' }} />
          </Form.Item>
        </div>
      </Form>
    </Modal>
  )

  const retakeModal$ = (
    <Modal
      open={retakeModal.open}
      title={`Rattrapage : ${retakeModal.grade?.moduleName ?? ''} — ${retakeModal.grade?.studentName ?? ''}`}
      onCancel={() => { setRetakeModal({ open: false, grade: null }); retakeForm.resetFields() }}
      onOk={() => retakeForm.submit()}
      okText="Enregistrer"
      confirmLoading={retakeMutation.isPending}
      width={420}
    >
      <Form
        form={retakeForm}
        layout="vertical"
        style={{ marginTop: 16 }}
        onFinish={(values) => {
          if (!retakeModal.grade) return
          retakeMutation.mutate({ id: retakeModal.grade.id, data: { retakeGrade: values.retakeGrade } })
        }}
      >
        {retakeModal.grade && (
          <Alert
            type="info"
            showIcon
            style={{ marginBottom: 16 }}
            message={`NF Normale : ${fmt(retakeModal.grade.nfNormal)} — NF Finale = min(10, max(NF_normale, note_ratt))`}
          />
        )}
        <Form.Item
          name="retakeGrade"
          label="Note de rattrapage"
          rules={[{ required: true, message: 'Saisissez la note de rattrapage' }]}
        >
          <InputNumber min={0} max={20} step={0.25} style={{ width: '100%' }} placeholder="0 – 20" />
        </Form.Item>
      </Form>
    </Modal>
  )

  const importCard = (showModules: typeof modules) => (
    <Card size="small" title="Import Excel par groupe" style={{ marginTop: 16 }}>
      <Space wrap>
        <Select
          placeholder="Module..."
          style={{ width: 260 }}
          showSearch
          optionFilterProp="label"
          onChange={(v) => { setImportModuleId(Number(v)); setImportGroupId(null); setImportErrors([]) }}
          options={showModules.map((m) => ({ value: m.id, label: `${m.code} — ${m.name}` }))}
        />
        <Select
          placeholder="Groupe..."
          style={{ width: 200 }}
          value={importGroupId}
          onChange={(v) => { setImportGroupId(Number(v)); setImportErrors([]) }}
          options={groups.map((g) => ({ value: g.id, label: g.name }))}
        />
        <Button icon={<DownloadOutlined />} onClick={handleDownloadTemplate}>Template</Button>
        <Upload beforeUpload={handleImport} showUploadList={false} accept=".xlsx,.xls" disabled={importMutation.isPending}>
          <Button icon={<UploadOutlined />} type="primary" loading={importMutation.isPending}>
            {importMutation.isPending ? 'Import en cours...' : 'Importer Excel'}
          </Button>
        </Upload>
      </Space>
      {importErrors.length > 0 && (
        <Alert type="warning" style={{ marginTop: 12 }}
          message={`${importErrors.length} ligne(s) non importée(s)`}
          description={<List size="small" dataSource={importErrors}
            renderItem={(err) => <List.Item style={{ padding: '2px 0', fontSize: 12, color: '#d46b08' }}>{err}</List.Item>} />}
          showIcon />
      )}
    </Card>
  )

  // ── Admin ──────────────────────────────────────────────────────────────────
  if (isAdmin) {
    return (
      <div>
        <Title level={3} style={{ margin: '0 0 20px' }}>Gestion des Notes</Title>
        <AdminGradeView />
      </div>
    )
  }

  // ── Chef de filière ────────────────────────────────────────────────────────
  if (isHead) {
    if (!myDeptId || assignmentsLoading) return null
    const headModuleIds = new Set(myAssignments.map((a) => a.moduleId))
    const headHasAssignments = myAssignments.length > 0
    return (
      <div>
        <Title level={3} style={{ margin: '0 0 20px' }}>Gestion des Notes</Title>
        <HeadGradeView
          deptId={myDeptId}
          assignedModuleIds={headModuleIds}
          onEdit={headHasAssignments ? openEdit : undefined}
        />
        {headHasAssignments && importCard(modules)}
        {editModal$}
      </div>
    )
  }

  // ── Enseignant sans affectation ────────────────────────────────────────────
  if (isTeacher && myAssignments.length === 0 && !assignmentsLoading) {
    return (
      <Card>
        <PageHeader title="Gestion des Notes" />
        <Alert type="info" message="Aucun module ne vous est affecté pour le moment." showIcon />
      </Card>
    )
  }

  // ── Enseignant ─────────────────────────────────────────────────────────────
  return (
    <div>
      <Title level={3} style={{ margin: '0 0 20px' }}>Gestion des Notes</Title>
      <TeacherGradeView
        assignments={myAssignments}
        editableModuleIds={editableModuleIds}
        viewableModuleIds={viewableModuleIds}
        retakeableModuleIds={retakeableModuleIds}
        onEdit={openEdit}
        onRetake={openRetake}
      />
      {editableImportModules.length > 0 && importCard(editableImportModules)}
      {editModal$}
      {retakeModal$}
    </div>
  )
}
