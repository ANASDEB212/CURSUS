import {
  App, Card, Table, Tag, Typography, Button, Space, Modal,
  Form, Select, DatePicker, Tabs, Row, Col, Statistic, Popconfirm,
} from 'antd'
import {
  PlusOutlined, StopOutlined, ClockCircleOutlined,
  CheckCircleOutlined, ExceptionOutlined, SyncOutlined, DeleteOutlined, UnlockOutlined,
} from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import dayjs from 'dayjs'
import { claimService } from '@/api/services/claim.service'
import { gradePeriodService } from '@/api/services/gradePeriod.service'
import { semesterService } from '@/api/services/semester.service'
import type { Claim, ClaimPeriod } from '@/types/claim.types'
import { ClaimStatus, GradePeriodType } from '@/types/enums'

const { Title } = Typography

const statusColor: Record<ClaimStatus, string> = {
  [ClaimStatus.PENDING]:        'default',
  [ClaimStatus.UNDER_REVIEW]:   'processing',
  [ClaimStatus.ACCEPTED]:       'success',
  [ClaimStatus.REJECTED]:       'error',
  [ClaimStatus.CONFIRMED]:      'success',
  [ClaimStatus.REJECTED_FINAL]: 'error',
  [ClaimStatus.CLOSED]:         'default',
}

const statusLabel: Record<ClaimStatus, string> = {
  [ClaimStatus.PENDING]:        'En attente',
  [ClaimStatus.UNDER_REVIEW]:   'En cours',
  [ClaimStatus.ACCEPTED]:       'Approuvée',
  [ClaimStatus.REJECTED]:       'Rejetée',
  [ClaimStatus.CONFIRMED]:      'Confirmée',
  [ClaimStatus.REJECTED_FINAL]: 'Rejetée (final)',
  [ClaimStatus.CLOSED]:         'Clôturée',
}

const claimTypeLabel: Record<string, string> = {
  CC: 'Contrôle Continu', TP: 'Travaux Pratiques',
  EF: 'Examen Final', NF_CALCUL: 'Erreur de calcul NF',
}

export default function ClaimPeriodAdmin() {
  const { message, modal } = App.useApp()
  const qc = useQueryClient()
  const [periodModal, setPeriodModal] = useState(false)
  const [periodForm] = Form.useForm()
  const [openDateVal, setOpenDateVal] = useState<dayjs.Dayjs | null>(null)
  const [selectedSemesterId, setSelectedSemesterId] = useState<number | null>(null)
  const [extendTarget, setExtendTarget] = useState<ClaimPeriod | null>(null)
  const [extendForm] = Form.useForm()
  const [extendOpenDateVal, setExtendOpenDateVal] = useState<dayjs.Dayjs | null>(null)

  const { data: claims = [], isLoading: claimsLoading } = useQuery({
    queryKey: ['claims-all'],
    queryFn: claimService.getAll,
    retry: 1,
  })

  const { data: globalStats, isLoading: statsLoading } = useQuery({
    queryKey: ['claims-stats-global'],
    queryFn: claimService.getGlobalStats,
    refetchInterval: 30_000,
  })

  const { data: periods = [], isLoading: periodsLoading } = useQuery({
    queryKey: ['claim-periods'],
    queryFn: claimService.getAllPeriods,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const { data: gradePeriods = [] } = useQuery({
    queryKey: ['grade-periods'],
    queryFn: gradePeriodService.getAll,
  })

  const alreadyUsedSessions: string[] = selectedSemesterId
    ? (periods as ClaimPeriod[])
        .filter((cp) => cp.semesterId === selectedSemesterId)
        .map((cp) => cp.type)
    : []

  const normalClaimExists = alreadyUsedSessions.includes(GradePeriodType.NORMAL)

  const availableSessions: GradePeriodType[] = selectedSemesterId
    ? gradePeriods
        .filter((gp) => gp.semesterId === selectedSemesterId && gp.isLocked)
        .map((gp) => gp.type)
        .filter((t) => !alreadyUsedSessions.includes(t))
        .filter((t) => t !== GradePeriodType.RETAKE || normalClaimExists)
    : []

  const createPeriodMutation = useMutation({
    mutationFn: (data: { semesterId: number; type: string; openDate: string; closeDate: string }) =>
      claimService.createPeriod(data),
    onSuccess: () => {
      message.success('Période de réclamation lancée — les étudiants sont notifiés')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
      setPeriodModal(false)
      periodForm.resetFields()
    },
    onError: (e: any) => {
      const raw: string = e?.response?.data?.message ?? 'Erreur lors du lancement'
      const sepIdx = raw.indexOf(' | ')
      if (sepIdx !== -1) {
        const prefix = raw.substring(0, sepIdx)
        const items = raw.substring(sepIdx + 3).split(' | ')
        // Group by filière — each item is "DeptName::ModuleInfo"
        const grouped: Record<string, string[]> = {}
        items.forEach((item) => {
          const sep = item.indexOf('::')
          const dept = sep !== -1 ? item.substring(0, sep) : 'Autre'
          const info = sep !== -1 ? item.substring(sep + 2) : item
          if (!grouped[dept]) grouped[dept] = []
          grouped[dept].push(info)
        })
        modal.error({
          title: prefix,
          content: (
            <div style={{ marginTop: 8 }}>
              {Object.entries(grouped).map(([dept, modules]) => (
                <div key={dept} style={{ marginBottom: 10 }}>
                  <strong style={{ color: '#262626' }}>Filière {dept}</strong>
                  <ul style={{ paddingLeft: 20, margin: '4px 0 0' }}>
                    {modules.map((m, i) => <li key={i}>{m}</li>)}
                  </ul>
                </div>
              ))}
            </div>
          ),
          width: 540,
        })
      } else {
        message.error(raw)
      }
    },
  })

  const closePeriodMutation = useMutation({
    mutationFn: (id: number) => claimService.closePeriod(id),
    onSuccess: () => {
      message.success('Période de réclamation clôturée')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
      qc.invalidateQueries({ queryKey: ['claims-stats-global'] })
      qc.invalidateQueries({ queryKey: ['claims-all'] })
    },
    onError: (e: any) => message.error(e?.response?.data?.message ?? 'Erreur lors de la clôture'),
  })

  const deletePeriodMutation = useMutation({
    mutationFn: (id: number) => claimService.deletePeriod(id),
    onSuccess: () => {
      message.success('Période supprimée')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
    },
    onError: (e: any) =>
      message.error(e?.response?.data?.message ?? 'Erreur lors de la suppression'),
  })

  const extendMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: { openDate: string; closeDate: string } }) =>
      claimService.extendPeriod(id, data),
    onSuccess: () => {
      message.success('Période de réclamation prolongée et réouverte')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
      setExtendTarget(null)
      extendForm.resetFields()
      setExtendOpenDateVal(null)
    },
    onError: (e: any) =>
      message.error(e?.response?.data?.message ?? 'Erreur lors de la prolongation'),
  })

  const adminDeleteMutation = useMutation({
    mutationFn: (id: number) => claimService.adminDelete(id),
    onSuccess: () => {
      message.success('Réclamation supprimée')
      qc.invalidateQueries({ queryKey: ['claims-all'] })
      qc.invalidateQueries({ queryKey: ['claims-stats-global'] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const adminDeleteAllMutation = useMutation({
    mutationFn: () => claimService.adminDeleteAll(),
    onSuccess: () => {
      message.success('Toutes les réclamations supprimées')
      qc.invalidateQueries({ queryKey: ['claims-all'] })
      qc.invalidateQueries({ queryKey: ['claims-stats-global'] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  // ── Stats ────────────────────────────────────────────────
  const total       = globalStats?.total      ?? 0
  const pending     = globalStats?.pending     ?? 0
  const underReview = globalStats?.underReview ?? 0
  const resolved    = globalStats?.resolved    ?? 0
  const activePeriods = (periods as ClaimPeriod[]).filter((p) => p.isActive).length
  const totalPeriods  = (periods as ClaimPeriod[]).length

  // ── Columns ──────────────────────────────────────────────
  const periodColumns = [
    { title: 'Semestre', dataIndex: 'semesterName', key: 'semesterName' },
    {
      title: 'Session', dataIndex: 'type', key: 'type', width: 110,
      render: (v: string) => (
        <Tag color={v === 'RETAKE' ? 'orange' : 'blue'}>
          {v === 'RETAKE' ? 'Rattrapage' : 'Normale'}
        </Tag>
      ),
    },
    {
      title: 'Ouverture', dataIndex: 'openDate', key: 'openDate', width: 150,
      render: (v: string) => dayjs(v).format('DD/MM/YYYY HH:mm'),
    },
    {
      title: 'Fermeture', dataIndex: 'closeDate', key: 'closeDate', width: 150,
      render: (v: string) => dayjs(v).format('DD/MM/YYYY HH:mm'),
    },
    {
      title: 'Statut', dataIndex: 'isActive', key: 'isActive', width: 110,
      render: (v: boolean) => (
        <Tag color={v ? 'green' : 'default'} icon={v ? <SyncOutlined spin /> : undefined}>
          {v ? 'Active' : 'Clôturée'}
        </Tag>
      ),
    },
    {
      title: 'Action', key: 'action', width: 230,
      render: (_: unknown, r: ClaimPeriod) => (
        <Space size={4}>
          {r.isActive && (
            <Popconfirm
              title="Clôturer cette période de réclamation ?"
              description="Les réclamations en attente seront automatiquement fermées."
              onConfirm={() => closePeriodMutation.mutate(r.id)}
              okText="Clôturer" cancelText="Annuler" okButtonProps={{ danger: true }}
            >
              <Button size="small" danger icon={<StopOutlined />}
                loading={closePeriodMutation.isPending}>
                Clôturer
              </Button>
            </Popconfirm>
          )}
          <Button
            size="small"
            icon={<UnlockOutlined />}
            onClick={() => {
              setExtendTarget(r)
              setExtendOpenDateVal(null)
            }}
          >
            Prolonger
          </Button>
          {!r.isActive && (
            <Popconfirm
              title="Supprimer cette période ?"
              description="Cette action est irréversible."
              onConfirm={() => deletePeriodMutation.mutate(r.id)}
              okText="Supprimer" cancelText="Annuler" okButtonProps={{ danger: true }}
            >
              <Button size="small" danger icon={<DeleteOutlined />}
                loading={deletePeriodMutation.isPending}>
                Supprimer
              </Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ]

  const claimColumns = [
    { title: 'Étudiant', dataIndex: 'studentName', key: 'studentName', width: 160 },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne', width: 100 },
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    { title: 'Semestre', dataIndex: 'semesterName', key: 'semesterName', width: 120 },
    {
      title: 'Type', dataIndex: 'type', key: 'type', width: 130,
      render: (v: string) => <Tag>{claimTypeLabel[v] ?? v}</Tag>,
    },
    {
      title: 'Statut', dataIndex: 'status', key: 'status', width: 130,
      render: (v: ClaimStatus) => <Tag color={statusColor[v]}>{statusLabel[v] ?? v}</Tag>,
    },
    {
      title: 'Note demandée', dataIndex: 'requestedGrade', key: 'requestedGrade', width: 110,
      render: (v: number) => v != null ? `${v}/20` : '—',
    },
    {
      title: 'Date', dataIndex: 'createdAt', key: 'createdAt', width: 100,
      render: (v: string) => v?.split('T')[0] ?? '—',
    },
    {
      title: 'Actions', key: 'actions', width: 80,
      render: (_: unknown, record: Claim) => (
        <Popconfirm
          title="Supprimer cette réclamation ?"
          onConfirm={() => adminDeleteMutation.mutate(record.id)}
          okText="Oui"
          cancelText="Non"
          okButtonProps={{ danger: true }}
        >
          <Button danger size="small" icon={<DeleteOutlined />} />
        </Popconfirm>
      ),
    },
  ]

  return (
    <Space direction="vertical" size="large" style={{ width: '100%' }}>
      <PageHeader
        title="Gestion des Réclamations"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={() => setPeriodModal(true)}>Lancer une période de réclamation</Button>}
      />

      {/* Périodes */}
      <Row gutter={16}>
        <Col span={8}>
          <Card bordered={false} style={{ background: activePeriods > 0 ? '#f6ffed' : '#f5f5f5' }}>
            <Statistic
              title="Périodes actives"
              value={activePeriods}
              prefix={<SyncOutlined style={{ color: activePeriods > 0 ? '#52c41a' : '#8c8c8c' }} spin={activePeriods > 0} />}
              valueStyle={{ color: activePeriods > 0 ? '#52c41a' : '#8c8c8c' }}
              loading={periodsLoading}
            />
          </Card>
        </Col>
        <Col span={8}>
          <Card bordered={false} style={{ background: '#fff7e6' }}>
            <Statistic
              title="Périodes clôturées"
              value={totalPeriods - activePeriods}
              prefix={<StopOutlined style={{ color: '#fa8c16' }} />}
              valueStyle={{ color: totalPeriods - activePeriods > 0 ? '#fa8c16' : undefined }}
              loading={periodsLoading}
            />
          </Card>
        </Col>
        <Col span={8}>
          <Card bordered={false} style={{ background: '#e6f4ff' }}>
            <Statistic
              title="Total périodes"
              value={totalPeriods}
              prefix={<ClockCircleOutlined style={{ color: '#1677ff' }} />}
              loading={periodsLoading}
            />
          </Card>
        </Col>
      </Row>

      {/* Stats réclamations */}
      <Row gutter={16}>
        <Col span={6}>
          <Card bordered={false} style={{ background: '#e6f4ff' }}>
            <Statistic
              title="Total réclamations"
              value={total}
              prefix={<ExceptionOutlined />}
              loading={statsLoading}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card bordered={false} style={{ background: '#fff7e6' }}>
            <Statistic
              title="En attente (chef)"
              value={pending}
              prefix={<ClockCircleOutlined style={{ color: '#fa8c16' }} />}
              valueStyle={{ color: '#fa8c16' }}
              loading={statsLoading}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card bordered={false} style={{ background: '#e6f7ff' }}>
            <Statistic
              title="En cours (enseignant)"
              value={underReview}
              prefix={<SyncOutlined style={{ color: '#1677ff' }} />}
              valueStyle={{ color: '#1677ff' }}
              loading={statsLoading}
            />
          </Card>
        </Col>
        <Col span={6}>
          <Card bordered={false} style={{ background: '#f6ffed' }}>
            <Statistic
              title="Résolues / Clôturées"
              value={resolved}
              prefix={<CheckCircleOutlined style={{ color: '#52c41a' }} />}
              valueStyle={{ color: '#52c41a' }}
              loading={statsLoading}
            />
          </Card>
        </Col>
      </Row>

      {/* Tabs */}
      <Card>
        <Tabs
          items={[
            {
              key: 'periods',
              label: (
                <Space>
                  Périodes de réclamation
                  {totalPeriods > 0 && (
                    <Tag
                      color={activePeriods > 0 ? 'green' : 'default'}
                      icon={activePeriods > 0 ? <SyncOutlined spin /> : undefined}
                      style={{ margin: 0 }}
                    >
                      {activePeriods > 0
                        ? `${activePeriods} active${activePeriods > 1 ? 's' : ''}`
                        : `${totalPeriods} clôturée${totalPeriods > 1 ? 's' : ''}`}
                    </Tag>
                  )}
                </Space>
              ),
              children: (
                <Table
                  dataSource={periods as ClaimPeriod[]}
                  columns={periodColumns}
                  rowKey="id"
                  loading={periodsLoading}
                  pagination={{ pageSize: 10 }}
                  size="small"
                  locale={{ emptyText: 'Aucune période de réclamation créée.' }}
                />
              ),
            },
            {
              key: 'claims',
              label: `Toutes les réclamations (${total})`,
              children: (
                <Space direction="vertical" size="middle" style={{ width: '100%' }}>
                  <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                    <Popconfirm
                      title="Supprimer toutes les réclamations ?"
                      description="Cette action est irréversible."
                      onConfirm={() => adminDeleteAllMutation.mutate()}
                      okText="Oui, tout supprimer"
                      cancelText="Annuler"
                      okButtonProps={{ danger: true }}
                    >
                      <Button
                        danger
                        icon={<DeleteOutlined />}
                        loading={adminDeleteAllMutation.isPending}
                        disabled={claims.length === 0}
                      >
                        Tout supprimer
                      </Button>
                    </Popconfirm>
                  </div>
                  <Table
                    dataSource={claims as Claim[]}
                    columns={claimColumns}
                    rowKey="id"
                    loading={claimsLoading}
                    pagination={{ pageSize: 15 }}
                    size="small"
                    locale={{ emptyText: 'Aucune réclamation.' }}
                  />
                </Space>
              ),
            },
          ]}
        />
      </Card>

      {/* Extend period modal */}
      <Modal
        open={!!extendTarget}
        title={`Prolonger la période — ${extendTarget?.semesterName} [${extendTarget?.type === 'RETAKE' ? 'Rattrapage' : 'Normale'}]`}
        onCancel={() => { setExtendTarget(null); extendForm.resetFields(); setExtendOpenDateVal(null) }}
        onOk={() => extendForm.submit()}
        okText="Prolonger et réouvrir"
        cancelText="Annuler"
        confirmLoading={extendMutation.isPending}
        width={480}
      >
        <Form
          form={extendForm}
          layout="vertical"
          style={{ marginTop: 16 }}
          onFinish={(v) => {
            if (!extendTarget) return
            extendMutation.mutate({
              id: extendTarget.id,
              data: {
                openDate: (v.openDate as dayjs.Dayjs).format('YYYY-MM-DDTHH:mm:ss'),
                closeDate: (v.closeDate as dayjs.Dayjs).format('YYYY-MM-DDTHH:mm:ss'),
              },
            })
          }}
        >
          <Form.Item name="openDate" label="Nouvelle date d'ouverture" rules={[{ required: true, message: 'Choisir une date' }]}>
            <DatePicker
              showTime
              style={{ width: '100%' }}
              format="DD/MM/YYYY HH:mm"
              disabledDate={(d) => d.isBefore(dayjs().startOf('day'))}
              disabledTime={(d) => {
                if (!d || !d.isSame(dayjs(), 'day')) return {}
                const now = dayjs()
                return {
                  disabledHours: () => Array.from({ length: now.hour() }, (_, i) => i),
                  disabledMinutes: (h) =>
                    h === now.hour()
                      ? Array.from({ length: now.minute() }, (_, i) => i)
                      : [],
                }
              }}
              onChange={(val) => {
                setExtendOpenDateVal(val)
                const close = extendForm.getFieldValue('closeDate') as dayjs.Dayjs | null
                if (val && close && close.isBefore(val)) {
                  extendForm.setFieldValue('closeDate', null)
                }
              }}
            />
          </Form.Item>
          <Form.Item name="closeDate" label="Nouvelle date de fermeture" rules={[{ required: true, message: 'Choisir une date' }]}>
            <DatePicker
              showTime
              style={{ width: '100%' }}
              format="DD/MM/YYYY HH:mm"
              disabledDate={(d) =>
                d.isBefore(dayjs().startOf('day')) ||
                (extendOpenDateVal != null && d.isBefore(extendOpenDateVal.startOf('day')))
              }
              disabledTime={(d) => {
                if (!extendOpenDateVal || !d) return {}
                if (!d.isSame(extendOpenDateVal, 'day')) return {}
                return {
                  disabledHours: () => Array.from({ length: extendOpenDateVal.hour() }, (_, i) => i),
                  disabledMinutes: (h) =>
                    h === extendOpenDateVal.hour()
                      ? Array.from({ length: extendOpenDateVal.minute() + 1 }, (_, i) => i)
                      : [],
                }
              }}
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* Create period modal */}
      <Modal
        open={periodModal}
        title="Lancer une période de réclamation"
        onCancel={() => {
          setPeriodModal(false)
          periodForm.resetFields()
          setOpenDateVal(null)
          setSelectedSemesterId(null)
        }}
        onOk={() => periodForm.submit()}
        okText="Lancer"
        cancelText="Annuler"
        confirmLoading={createPeriodMutation.isPending}
        width={480}
      >
        <Form
          form={periodForm}
          layout="vertical"
          style={{ marginTop: 16 }}
          onFinish={(v) =>
            createPeriodMutation.mutate({
              semesterId: v.semesterId,
              type: v.type,
              openDate: (v.openDate as dayjs.Dayjs).format('YYYY-MM-DDTHH:mm:ss'),
              closeDate: (v.closeDate as dayjs.Dayjs).format('YYYY-MM-DDTHH:mm:ss'),
            })
          }
        >
          <Form.Item name="semesterId" label="Semestre" rules={[{ required: true, message: 'Choisir un semestre' }]}>
            <Select
              placeholder="Sélectionner un semestre..."
              showSearch
              filterOption={(input, opt) =>
                (opt?.children as string)?.toLowerCase().includes(input.toLowerCase())
              }
              onChange={(val: number) => {
                setSelectedSemesterId(val)
                periodForm.setFieldValue('type', undefined)
              }}
            >
              {semesters.map((s) => (
                <Select.Option key={s.id} value={s.id}>{s.name}</Select.Option>
              ))}
            </Select>
          </Form.Item>
          <Form.Item name="type" label="Session" rules={[{ required: true, message: 'Choisir une session' }]}>
            <Select
              placeholder={
                !selectedSemesterId
                  ? 'Sélectionnez d\'abord un semestre'
                  : availableSessions.length === 0
                  ? 'Aucune session disponible pour ce semestre'
                  : !normalClaimExists && availableSessions.includes(GradePeriodType.NORMAL)
                  ? 'Créez d\'abord la session Normale'
                  : 'Choisir une session...'
              }
              disabled={!selectedSemesterId || availableSessions.length === 0}
            >
              {availableSessions.includes(GradePeriodType.NORMAL) && (
                <Select.Option value="NORMAL">Normale</Select.Option>
              )}
              {availableSessions.includes(GradePeriodType.RETAKE) && (
                <Select.Option value="RETAKE">Rattrapage</Select.Option>
              )}
            </Select>
          </Form.Item>
          <Form.Item name="openDate" label="Date d'ouverture" rules={[{ required: true, message: 'Choisir une date' }]}>
            <DatePicker
              showTime
              style={{ width: '100%' }}
              format="DD/MM/YYYY HH:mm"
              disabledDate={(d) => d.isBefore(dayjs().startOf('day'))}
              disabledTime={(d) => {
                if (!d || !d.isSame(dayjs(), 'day')) return {}
                const now = dayjs()
                return {
                  disabledHours: () => Array.from({ length: now.hour() }, (_, i) => i),
                  disabledMinutes: (h) =>
                    h === now.hour()
                      ? Array.from({ length: now.minute() }, (_, i) => i)
                      : [],
                }
              }}
              onChange={(val) => {
                setOpenDateVal(val)
                const close = periodForm.getFieldValue('closeDate') as dayjs.Dayjs | null
                if (val && close && close.isBefore(val)) {
                  periodForm.setFieldValue('closeDate', null)
                }
              }}
            />
          </Form.Item>
          <Form.Item name="closeDate" label="Date de fermeture" rules={[{ required: true, message: 'Choisir une date' }]}>
            <DatePicker
              showTime
              style={{ width: '100%' }}
              format="DD/MM/YYYY HH:mm"
              disabledDate={(d) =>
                d.isBefore(dayjs().startOf('day')) ||
                (openDateVal != null && d.isBefore(openDateVal.startOf('day')))
              }
              disabledTime={(d) => {
                if (!openDateVal || !d) return {}
                if (!d.isSame(openDateVal, 'day')) return {}
                return {
                  disabledHours: () => Array.from({ length: openDateVal.hour() }, (_, i) => i),
                  disabledMinutes: (h) =>
                    h === openDateVal.hour()
                      ? Array.from({ length: openDateVal.minute() + 1 }, (_, i) => i)
                      : [],
                }
              }}
            />
          </Form.Item>
        </Form>
      </Modal>
    </Space>
  )
}
