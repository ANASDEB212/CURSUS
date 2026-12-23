import {
  Table, Card, Typography, Button, Tag, Space, App,
  Modal, Form, Select, Popconfirm, DatePicker,
} from 'antd'
import {
  PlusOutlined, LockOutlined, UnlockOutlined, DeleteOutlined,
} from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, useEffect } from 'react'
import dayjs from 'dayjs'
import { gradePeriodService } from '@/api/services/gradePeriod.service'
import { semesterService } from '@/api/services/semester.service'
import { claimService } from '@/api/services/claim.service'
import { GradePeriodType } from '@/types/enums'
import type { GradePeriod, CreateGradePeriodRequest, ExtendGradePeriodRequest } from '@/types/gradePeriod.types'
import type { ClaimPeriod } from '@/types/claim.types'

const { Title } = Typography
const { RangePicker } = DatePicker

export default function GradePeriodList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [createOpen, setCreateOpen] = useState(false)
  const [extendTarget, setExtendTarget] = useState<GradePeriod | null>(null)
  const [form] = Form.useForm()
  const [extendForm] = Form.useForm()
  const [selectedSemesterId, setSelectedSemesterId] = useState<number | null>(null)
  const [now, setNow] = useState(() => dayjs())

  useEffect(() => {
    const timer = setInterval(() => setNow(dayjs()), 60_000)
    return () => clearInterval(timer)
  }, [])

  const { data: periods = [], isLoading } = useQuery({
    queryKey: ['grade-periods'],
    queryFn: gradePeriodService.getAll,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const { data: claimPeriods = [] } = useQuery({
    queryKey: ['claim-periods'],
    queryFn: claimService.getAllPeriods,
  })

  const createMutation = useMutation({
    mutationFn: (data: CreateGradePeriodRequest) => gradePeriodService.create(data),
    onSuccess: () => {
      message.success('Période de saisie créée')
      qc.invalidateQueries({ queryKey: ['grade-periods'] })
      setCreateOpen(false)
      form.resetFields()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la création'
      message.error(msg)
    },
  })

  const lockMutation = useMutation({
    mutationFn: (id: number) => gradePeriodService.lock(id),
    onSuccess: () => {
      message.success('Période verrouillée')
      qc.invalidateQueries({ queryKey: ['grade-periods'] })
    },
    onError: (err: any) => message.error(err?.response?.data?.message ?? 'Erreur lors du verrouillage'),
  })

  const unlockMutation = useMutation({
    mutationFn: (id: number) => gradePeriodService.unlock(id),
    onSuccess: () => {
      message.success('Période déverrouillée')
      qc.invalidateQueries({ queryKey: ['grade-periods'] })
    },
    onError: (err: any) =>
      message.error(err?.response?.data?.message ?? 'Erreur lors du déverrouillage'),
  })

  const extendMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: ExtendGradePeriodRequest }) =>
      gradePeriodService.extend(id, data),
    onSuccess: () => {
      message.success('Période prolongée et déverrouillée')
      qc.invalidateQueries({ queryKey: ['grade-periods'] })
      setExtendTarget(null)
      extendForm.resetFields()
    },
    onError: (err: any) => {
      message.error(err?.response?.data?.message ?? 'Erreur lors de la prolongation')
    },
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => gradePeriodService.delete(id),
    onSuccess: () => {
      message.success('Période supprimée')
      qc.invalidateQueries({ queryKey: ['grade-periods'] })
    },
    onError: (err: any) => message.error(err?.response?.data?.message ?? 'Erreur lors de la suppression'),
  })

  const handleFinish = (values: {
    semesterId: number
    type: string
    dateRange: [dayjs.Dayjs, dayjs.Dayjs]
  }) => {
    createMutation.mutate({
      semesterId: values.semesterId,
      type: values.type as CreateGradePeriodRequest['type'],
      openDate: values.dateRange[0].format('YYYY-MM-DDTHH:mm:ss'),
      closeDate: values.dateRange[1].format('YYYY-MM-DDTHH:mm:ss'),
    })
  }

  const usedTypes = selectedSemesterId
    ? (periods as GradePeriod[])
        .filter((p) => p.semesterId === selectedSemesterId)
        .map((p) => p.type)
    : []
  const normalExists = usedTypes.includes(GradePeriodType.NORMAL)

  const normalClaimClosed = selectedSemesterId
    ? (claimPeriods as ClaimPeriod[]).some(
        (cp) => cp.semesterId === selectedSemesterId
          && cp.type === GradePeriodType.NORMAL
          && !cp.isActive
      )
    : false

  const availableTypes = [GradePeriodType.NORMAL, GradePeriodType.RETAKE].filter((t) => {
    if (usedTypes.includes(t)) return false
    if (t === GradePeriodType.RETAKE && !normalExists) return false
    if (t === GradePeriodType.RETAKE && !normalClaimClosed) return false
    return true
  })

  const formatDate = (iso: string) =>
    iso ? dayjs(iso).format('DD/MM/YYYY HH:mm') : '—'

  const isCloseDatePast = (p: GradePeriod) => now.isAfter(dayjs(p.closeDate))
  const isExpired = (p: GradePeriod) => !p.isLocked && isCloseDatePast(p)

  const hasClaimPeriod = (p: GradePeriod) =>
    (claimPeriods as ClaimPeriod[]).some(
      (cp) => cp.semesterId === p.semesterId && cp.type === p.type
    )

  const hasActiveClaimPeriod = (p: GradePeriod) =>
    (claimPeriods as ClaimPeriod[]).some(
      (cp) => cp.semesterId === p.semesterId && cp.type === p.type && cp.isActive
    )

  const columns = [
    { title: 'Semestre', dataIndex: 'semesterName', key: 'semesterName' },
    {
      title: 'Type',
      dataIndex: 'type',
      key: 'type',
      render: (v: string) => (
        <Tag color={v === GradePeriodType.RETAKE ? 'orange' : 'blue'}>{v}</Tag>
      ),
    },
    {
      title: 'Ouverture',
      dataIndex: 'openDate',
      key: 'openDate',
      render: (v: string) => formatDate(v),
    },
    {
      title: 'Fermeture',
      dataIndex: 'closeDate',
      key: 'closeDate',
      render: (v: string) => formatDate(v),
    },
    {
      title: 'Statut',
      key: 'status',
      render: (_: unknown, r: GradePeriod) => {
        if (r.isLocked) return <Tag color="red">Verrouillée</Tag>
        if (isExpired(r)) return <Tag color="default">Expirée</Tag>
        if (now.isBefore(dayjs(r.openDate))) return <Tag color="default">À venir</Tag>
        return <Tag color="green">Ouverte</Tag>
      },
    },
    {
      title: 'Actions',
      key: 'actions',
      render: (_: unknown, r: GradePeriod) => (
        <Space>
          {r.isLocked && hasActiveClaimPeriod(r) ? (
            <Tag color="default" style={{ margin: 0 }}>Réclamation ouverte</Tag>
          ) : r.isLocked && hasClaimPeriod(r) ? (
            <Tag color="default" style={{ margin: 0 }}>Réclamation fermée</Tag>
          ) : r.isLocked ? (
            // Verrouillée (date passée ou future), sans réclamation → ouvrir le modal calendrier
            <Button
              size="small"
              icon={<UnlockOutlined />}
              onClick={() => setExtendTarget(r)}
            >
              Déverrouiller
            </Button>
          ) : (
            <Popconfirm
              title="Verrouiller cette période ?"
              description={`La période de saisie du semestre "${r.semesterName}" [${r.type}] sera bloquée. Les enseignants ne pourront plus saisir de notes.`}
              onConfirm={() => lockMutation.mutate(r.id)}
              okText="Confirmer" cancelText="Annuler"
            >
              <Button size="small" danger icon={<LockOutlined />}>
                Verrouiller
              </Button>
            </Popconfirm>
          )}
          <Popconfirm
            title="Supprimer cette période ?"
            description={`La période de saisie du semestre "${r.semesterName}" [${r.type}] sera définitivement supprimée.`}
            onConfirm={() => deleteMutation.mutate(r.id)}
            okText="Supprimer" okButtonProps={{ danger: true }} cancelText="Annuler"
          >
            <Button size="small" danger icon={<DeleteOutlined />} />
          </Popconfirm>
        </Space>
      ),
    },
  ]

  const sorted = [...periods].sort(
    (a, b) => new Date(b.openDate).getTime() - new Date(a.openDate).getTime()
  )

  return (
    <Card>
      <PageHeader
        title="Périodes de Saisie des Notes"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>Nouvelle période</Button>}
      />

      <Table
        dataSource={sorted}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        size="small"
        pagination={{ pageSize: 15, showSizeChanger: false }}
      />

      <Modal
        open={createOpen}
        title="Nouvelle période de saisie"
        onCancel={() => { setCreateOpen(false); form.resetFields(); setSelectedSemesterId(null) }}
        onOk={() => form.submit()}
        okText="Créer"
        okButtonProps={{ disabled: !!selectedSemesterId && availableTypes.length === 0 }}
        confirmLoading={createMutation.isPending}
        width={520}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleFinish}
          style={{ marginTop: 16 }}
        >
          <Form.Item name="semesterId" label="Semestre" rules={[{ required: true }]}>
            <Select
              placeholder="Sélectionner un semestre"
              options={semesters.map((s) => ({ value: s.id, label: s.name }))}
              showSearch
              filterOption={(input, opt) =>
                (opt?.label as string ?? '').toLowerCase().includes(input.toLowerCase())
              }
              onChange={(val: number) => {
                setSelectedSemesterId(val)
                form.setFieldValue('type', undefined)
              }}
            />
          </Form.Item>
          <Form.Item name="type" label="Type de session" rules={[{ required: true }]}>
            <Select
              placeholder={
                !selectedSemesterId
                  ? 'Sélectionnez d\'abord un semestre'
                  : usedTypes.includes(GradePeriodType.NORMAL) && usedTypes.includes(GradePeriodType.RETAKE)
                  ? 'Les deux sessions existent déjà pour ce semestre'
                  : !normalExists
                  ? 'Créez d\'abord la session Normale'
                  : normalExists && !normalClaimClosed
                  ? 'La période de réclamation normale doit être terminée avant de créer le rattrapage'
                  : 'Choisir...'
              }
              disabled={!selectedSemesterId || availableTypes.length === 0}
              options={availableTypes.map((t) => ({
                value: t,
                label: t === GradePeriodType.NORMAL ? 'Normale' : 'Rattrapage',
              }))}
            />
          </Form.Item>
          <Form.Item
            name="dateRange"
            label="Période d'ouverture"
            rules={[{ required: true, message: 'Sélectionnez les dates' }]}
          >
            <RangePicker
              showTime={{ format: 'HH:mm' }}
              format="DD/MM/YYYY HH:mm"
              style={{ width: '100%' }}
              disabledDate={(current) => current && current < dayjs().startOf('day')}
              disabledTime={(date) => {
                if (date && date.isSame(dayjs(), 'day')) {
                  const now = dayjs()
                  return {
                    disabledHours: () => Array.from({ length: now.hour() }, (_, i) => i),
                    disabledMinutes: (hour: number) =>
                      hour === now.hour()
                        ? Array.from({ length: now.minute() }, (_, i) => i)
                        : [],
                  }
                }
                return {}
              }}
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* Extend modal — for expired periods */}
      <Modal
        open={!!extendTarget}
        title={`Prolonger la période — ${extendTarget?.semesterName} [${extendTarget?.type}]`}
        onCancel={() => { setExtendTarget(null); extendForm.resetFields() }}
        onOk={() => extendForm.submit()}
        okText="Prolonger et déverrouiller"
        confirmLoading={extendMutation.isPending}
        width={520}
      >
        <Form
          form={extendForm}
          layout="vertical"
          style={{ marginTop: 16 }}
          onFinish={(values: { dateRange: [dayjs.Dayjs, dayjs.Dayjs] }) => {
            if (!extendTarget) return
            extendMutation.mutate({
              id: extendTarget.id,
              data: {
                openDate: values.dateRange[0].format('YYYY-MM-DDTHH:mm:ss'),
                closeDate: values.dateRange[1].format('YYYY-MM-DDTHH:mm:ss'),
              },
            })
          }}
        >
          <Form.Item
            name="dateRange"
            label="Nouvelle période d'ouverture"
            rules={[{ required: true, message: 'Sélectionnez les nouvelles dates' }]}
          >
            <RangePicker
              showTime={{ format: 'HH:mm' }}
              format="DD/MM/YYYY HH:mm"
              style={{ width: '100%' }}
              disabledDate={(current) => current && current < dayjs().startOf('day')}
              disabledTime={(date) => {
                if (date && date.isSame(dayjs(), 'day')) {
                  const now = dayjs()
                  return {
                    disabledHours: () => Array.from({ length: now.hour() }, (_, i) => i),
                    disabledMinutes: (hour: number) =>
                      hour === now.hour()
                        ? Array.from({ length: now.minute() }, (_, i) => i)
                        : [],
                  }
                }
                return {}
              }}
            />
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  )
}
