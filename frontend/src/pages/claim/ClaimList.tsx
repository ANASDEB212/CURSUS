import {
  App, Card, Table, Tag, Typography, Button, Space, Modal, Form,
  Input, InputNumber, Select, Tabs, Spin, Alert, DatePicker, Popconfirm,
} from 'antd'
import { SendOutlined, CheckOutlined, CloseOutlined, PlusOutlined, StopOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import dayjs from 'dayjs'
import api from '@/api/axios.config'
import { claimService } from '@/api/services/claim.service'
import { semesterService } from '@/api/services/semester.service'
import type { Claim, ClaimPeriod } from '@/types/claim.types'
import { ClaimStatus } from '@/types/enums'
import { useAuth } from '@/contexts/AuthContext'
import { Role } from '@/types/enums'

const { Title, Text } = Typography

const statusColor: Record<ClaimStatus, string> = {
  [ClaimStatus.PENDING]:       'default',
  [ClaimStatus.UNDER_REVIEW]:  'processing',
  [ClaimStatus.ACCEPTED]:      'success',
  [ClaimStatus.REJECTED]:      'error',
  [ClaimStatus.CONFIRMED]:     'success',
  [ClaimStatus.REJECTED_FINAL]:'error',
  [ClaimStatus.CLOSED]:        'default',
}

const statusLabel: Record<ClaimStatus, string> = {
  [ClaimStatus.PENDING]:       'En attente',
  [ClaimStatus.UNDER_REVIEW]:  'En cours d\'examen',
  [ClaimStatus.ACCEPTED]:      'Approuvée',
  [ClaimStatus.REJECTED]:      'Rejetée',
  [ClaimStatus.CONFIRMED]:     'Confirmée',
  [ClaimStatus.REJECTED_FINAL]:'Rejetée (final)',
  [ClaimStatus.CLOSED]:        'Clôturée',
}

const claimTypeLabel: Record<string, string> = {
  CC: 'Contrôle Continu', TP: 'Travaux Pratiques',
  EF: 'Examen Final', NF_CALCUL: 'Erreur de calcul NF',
}

export default function ClaimList() {
  const { message } = App.useApp()
  const { user } = useAuth()
  const qc = useQueryClient()

  const isAdmin   = user?.role === Role.ROLE_ADMIN
  const isHead    = user?.role === Role.ROLE_HEAD_OF_DEPARTMENT
  const isTeacher = user?.role === Role.ROLE_TEACHER

  const [respondModal, setRespondModal]     = useState<{ open: boolean; claim: Claim | null }>({ open: false, claim: null })
  const [periodModal, setPeriodModal]       = useState(false)
  const [openDateVal, setOpenDateVal]       = useState<ReturnType<typeof dayjs> | null>(null)
  const [respondForm] = Form.useForm()
  const [periodForm]  = Form.useForm()

  // HOD: load profile to get departmentId
  const { data: profile, isLoading: profileLoading, isError: profileError } = useQuery({
    queryKey: ['my-hod-profile'],
    queryFn: () => api.get('/profile/me').then((r) => r.data),
    enabled: isHead || isAdmin,
  })

  const hodDeptId: number | null = profile?.departmentId ?? null

  // HOD/Admin: PENDING claims for their department
  const { data: deptClaims = [], isLoading: deptLoading } = useQuery({
    queryKey: ['claims-dept', hodDeptId],
    queryFn: () => claimService.getByDepartment(hodDeptId!),
    enabled: (isHead || isAdmin) && !!hodDeptId,
  })

  // Teacher / Head (when teaching modules): UNDER_REVIEW claims assigned to them
  const { data: assignedClaims = [], isLoading: assignedLoading } = useQuery({
    queryKey: ['claims-assigned'],
    queryFn: claimService.getAssigned,
    enabled: isTeacher || isHead,
  })

  // Claim periods (admin/head)
  const { data: periods = [], isLoading: periodsLoading } = useQuery({
    queryKey: ['claim-periods'],
    queryFn: claimService.getAllPeriods,
    enabled: isHead || isAdmin,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
    enabled: isHead || isAdmin,
  })

  // ── Mutations ────────────────────────────────────────────
  const transmitMutation = useMutation({
    mutationFn: (id: number) => claimService.transmit(id),
    onSuccess: () => {
      message.success('Réclamation transmise à l\'enseignant')
      qc.invalidateQueries({ queryKey: ['claims-dept'] })
    },
    onError: (e: any) => {
      const msg: string = e?.response?.data?.message ?? ''
      if (msg.includes('plus disponible') || msg.includes('clôturée automatiquement')) {
        message.warning(msg)
        qc.invalidateQueries({ queryKey: ['claims-dept'] })
      } else {
        message.error(msg || 'Erreur lors de la transmission')
      }
    },
  })

  const respondMutation = useMutation({
    mutationFn: (data: { id: number; decision: string; comment?: string; correctedGrade?: number }) =>
      claimService.teacherReview(data.id, { decision: data.decision, comment: data.comment, correctedGrade: data.correctedGrade }),
    onSuccess: () => {
      message.success('Décision enregistrée')
      qc.invalidateQueries({ queryKey: ['claims-assigned'] })
      qc.invalidateQueries({ queryKey: ['claims-dept'] })
      setRespondModal({ open: false, claim: null })
      respondForm.resetFields()
    },
    onError: (e: any) => {
      const msg: string = e?.response?.data?.message ?? ''
      if (msg.includes('plus disponible') || msg.includes('clôturée automatiquement')) {
        message.warning(msg)
        qc.invalidateQueries({ queryKey: ['claims-assigned'] })
        qc.invalidateQueries({ queryKey: ['claims-dept'] })
        setRespondModal({ open: false, claim: null })
        respondForm.resetFields()
      } else {
        message.error(msg || 'Erreur lors de la décision')
      }
    },
  })

  const createPeriodMutation = useMutation({
    mutationFn: (data: { semesterId: number; type: string; openDate: string; closeDate: string }) =>
      claimService.createPeriod(data),
    onSuccess: () => {
      message.success('Période de réclamation créée')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
      setPeriodModal(false)
      periodForm.resetFields()
    },
    onError: () => message.error('Erreur lors de la création'),
  })

  const closePeriodMutation = useMutation({
    mutationFn: (id: number) => claimService.closePeriod(id),
    onSuccess: () => {
      message.success('Période clôturée')
      qc.invalidateQueries({ queryKey: ['claim-periods'] })
    },
    onError: () => message.error('Erreur lors de la clôture'),
  })

  // ── Computed ─────────────────────────────────────────────
  const assignedIds = new Set((assignedClaims as Claim[]).map((c) => c.id))

  // ── Columns ─────────────────────────────────────────────
  const headColumns = [
    { title: 'Étudiant', dataIndex: 'studentName', key: 'studentName' },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne', width: 100 },
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    {
      title: 'Type', dataIndex: 'type', key: 'type', width: 130,
      render: (v: string) => <Tag>{claimTypeLabel[v] ?? v}</Tag>,
    },
    { title: 'Description', dataIndex: 'description', key: 'description', ellipsis: true },
    {
      title: 'Statut', dataIndex: 'status', key: 'status', width: 130,
      render: (v: ClaimStatus) => <Tag color={statusColor[v]}>{statusLabel[v] ?? v}</Tag>,
    },
    {
      title: 'Date', dataIndex: 'createdAt', key: 'createdAt', width: 100,
      render: (v: string) => v?.split('T')[0] ?? '—',
    },
    {
      title: 'Action', key: 'action', width: 140,
      render: (_: unknown, r: Claim) => {
        if (r.status === ClaimStatus.PENDING) {
          return (
            <Popconfirm
              title="Transmettre cette réclamation à l'enseignant du module ?"
              onConfirm={() => transmitMutation.mutate(r.id)}
              okText="Transmettre" cancelText="Annuler"
            >
              <Button size="small" type="primary" icon={<SendOutlined />}
                loading={transmitMutation.isPending}>
                Transmettre
              </Button>
            </Popconfirm>
          )
        }
        if (r.status === ClaimStatus.UNDER_REVIEW && assignedIds.has(r.id)) {
          return (
            <Button size="small" type="primary"
              icon={<CheckOutlined />}
              onClick={() => { setRespondModal({ open: true, claim: r }); respondForm.resetFields() }}>
              Décider
            </Button>
          )
        }
        return null
      },
    },
  ]

  const teacherColumns = [
    { title: 'Étudiant', dataIndex: 'studentName', key: 'studentName' },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne', width: 100 },
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    {
      title: 'Type', dataIndex: 'type', key: 'type', width: 130,
      render: (v: string) => <Tag>{claimTypeLabel[v] ?? v}</Tag>,
    },
    {
      title: 'Note demandée', dataIndex: 'requestedGrade', key: 'requestedGrade', width: 110,
      render: (v: number) => v != null ? `${v} / 20` : '—',
    },
    { title: 'Description', dataIndex: 'description', key: 'description', ellipsis: true },
    {
      title: 'Date', dataIndex: 'createdAt', key: 'createdAt', width: 100,
      render: (v: string) => v?.split('T')[0] ?? '—',
    },
    {
      title: 'Action', key: 'action', width: 100,
      render: (_: unknown, r: Claim) => (
        <Button size="small" type="primary"
          onClick={() => { setRespondModal({ open: true, claim: r }); respondForm.resetFields() }}>
          Répondre
        </Button>
      ),
    },
  ]

  const periodColumns = [
    { title: 'Semestre', dataIndex: 'semesterName', key: 'semesterName' },
    {
      title: 'Session', dataIndex: 'type', key: 'type', width: 100,
      render: (v: string) => <Tag>{v === 'RETAKE' ? 'Rattrapage' : 'Normale'}</Tag>,
    },
    {
      title: 'Ouverture', dataIndex: 'openDate', key: 'openDate', width: 140,
      render: (v: string) => dayjs(v).format('DD/MM/YYYY HH:mm'),
    },
    {
      title: 'Fermeture', dataIndex: 'closeDate', key: 'closeDate', width: 140,
      render: (v: string) => dayjs(v).format('DD/MM/YYYY HH:mm'),
    },
    {
      title: 'Statut', dataIndex: 'isActive', key: 'isActive', width: 100,
      render: (v: boolean) => <Tag color={v ? 'green' : 'default'}>{v ? 'Active' : 'Clôturée'}</Tag>,
    },
    {
      title: 'Action', key: 'action', width: 100,
      render: (_: unknown, r: ClaimPeriod) =>
        r.isActive && isAdmin ? (
          <Popconfirm
            title="Clôturer cette période de réclamation ?"
            onConfirm={() => closePeriodMutation.mutate(r.id)}
            okText="Clôturer" cancelText="Annuler"
          >
            <Button size="small" danger icon={<StopOutlined />}>Clôturer</Button>
          </Popconfirm>
        ) : null,
    },
  ]

  // ── Decide modal (shared: teacher + head-as-teacher) ────────────────────────
  const decideModal = (
    <Modal
      open={respondModal.open}
      title={`Décision — ${respondModal.claim?.studentName} — ${respondModal.claim?.moduleName}`}
      onCancel={() => { setRespondModal({ open: false, claim: null }); respondForm.resetFields() }}
      onOk={() => respondForm.submit()}
      okText="Confirmer la décision"
      confirmLoading={respondMutation.isPending}
      width={480}
    >
      {respondModal.claim && (
        <div style={{ background: '#f5f5f5', borderRadius: 6, padding: '8px 12px', marginBottom: 16, fontSize: 13 }}>
          <Text type="secondary">Type : {claimTypeLabel[respondModal.claim.type] ?? respondModal.claim.type}</Text>
          {respondModal.claim.requestedGrade != null && (
            <span style={{ marginLeft: 16 }}>Note demandée : <strong>{respondModal.claim.requestedGrade}/20</strong></span>
          )}
          {respondModal.claim.description && (
            <div style={{ marginTop: 4 }}>{respondModal.claim.description}</div>
          )}
        </div>
      )}
      <Form form={respondForm} layout="vertical"
        onFinish={(v) => respondMutation.mutate({ id: respondModal.claim!.id, ...v })}
        style={{ marginTop: 8 }}>
        <Form.Item name="decision" label="Décision" rules={[{ required: true }]}>
          <Select placeholder="Choisir...">
            <Select.Option value="ACCEPTED">
              <CheckOutlined style={{ color: '#52c41a' }} /> APPROUVÉ (modification de note)
            </Select.Option>
            <Select.Option value="REJECTED">
              <CloseOutlined style={{ color: '#f5222d' }} /> REJETÉ
            </Select.Option>
          </Select>
        </Form.Item>
        <Form.Item noStyle shouldUpdate={(prev, cur) => prev.decision !== cur.decision}>
          {({ getFieldValue }) => getFieldValue('decision') === 'ACCEPTED' && (
            <Form.Item name="correctedGrade" label="Note corrigée">
              <InputNumber min={0} max={20} step={0.25} style={{ width: '100%' }}
                placeholder="Nouvelle note (laisser vide si pas de changement)" />
            </Form.Item>
          )}
        </Form.Item>
        <Form.Item name="comment" label="Commentaire (optionnel)">
          <Input.TextArea {...({ rows: 3, placeholder: 'Justification...' } as any)} />
        </Form.Item>
      </Form>
    </Modal>
  )

  // ── Loading / Error guards ────────────────────────────────
  if ((isHead || isAdmin) && profileLoading) {
    return <Spin size="large" style={{ display: 'block', margin: '80px auto' }} />
  }
  if (isHead && profileError) {
    return <Alert type="error" message="Impossible de charger votre profil"
      style={{ maxWidth: 500, margin: '40px auto' }} />
  }

  // ── Teacher view ─────────────────────────────────────────
  if (isTeacher) {
    return (
      <Card>
        <PageHeader title="Réclamations à traiter" />
        <Table
          dataSource={assignedClaims as Claim[]}
          columns={teacherColumns}
          rowKey="id"
          loading={assignedLoading}
          pagination={{ pageSize: 15 }}
          size="small"
          locale={{ emptyText: 'Aucune réclamation transmise pour vos modules.' }}
        />
        {decideModal}
      </Card>
    )
  }

  // ── Chef / Admin view ────────────────────────────────────
  const tabItems = [
    {
      key: 'claims',
      label: 'Réclamations',
      children: (
        <>
          {isHead && !hodDeptId ? (
            <Alert type="warning" message="Aucune filière rattachée à votre compte."
              style={{ maxWidth: 500, marginTop: 16 }} />
          ) : (
            <Table
              dataSource={deptClaims as Claim[]}
              columns={headColumns}
              rowKey="id"
              loading={deptLoading}
              pagination={{ pageSize: 15 }}
              size="small"
              locale={{ emptyText: 'Aucune réclamation.' }}
            />
          )}
        </>
      ),
    },
    {
      key: 'periods',
      label: 'Périodes de réclamation',
      children: (
        <>
          <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 12 }}>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => setPeriodModal(true)}>
              Nouvelle période
            </Button>
          </div>
          <Table
            dataSource={periods as ClaimPeriod[]}
            columns={periodColumns}
            rowKey="id"
            loading={periodsLoading}
            pagination={{ pageSize: 10 }}
            size="small"
            locale={{ emptyText: 'Aucune période créée.' }}
          />
        </>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Gestion des réclamations"
        subtitle={profile?.departmentName ? `Filière : ${profile.departmentName}` : undefined}
      />

      <Tabs items={tabItems} />

      {decideModal}

      {/* Create period modal */}
      <Modal
        open={periodModal}
        title="Créer une période de réclamation"
        onCancel={() => { setPeriodModal(false); periodForm.resetFields(); setOpenDateVal(null) }}
        onOk={() => periodForm.submit()}
        okText="Créer"
        confirmLoading={createPeriodMutation.isPending}
        width={460}
      >
        <Form form={periodForm} layout="vertical"
          onFinish={(v) => createPeriodMutation.mutate({
            semesterId: v.semesterId,
            type: v.type,
            openDate: v.openDate.format('YYYY-MM-DDTHH:mm:ss'),
            closeDate: v.closeDate.format('YYYY-MM-DDTHH:mm:ss'),
          })}
          style={{ marginTop: 16 }}>
          <Form.Item name="semesterId" label="Semestre" rules={[{ required: true }]}>
            <Select placeholder="Sélectionner un semestre...">
              {semesters.map((s) => (
                <Select.Option key={s.id} value={s.id}>{s.name}</Select.Option>
              ))}
            </Select>
          </Form.Item>
          <Form.Item name="type" label="Session" rules={[{ required: true }]}>
            <Select>
              <Select.Option value="NORMAL">Normale</Select.Option>
              <Select.Option value="RETAKE">Rattrapage</Select.Option>
            </Select>
          </Form.Item>
          <Form.Item name="openDate" label="Date d'ouverture" rules={[{ required: true }]}>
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
                  disabledMinutes: (h: number) =>
                    h === now.hour()
                      ? Array.from({ length: now.minute() }, (_, i) => i)
                      : [],
                }
              }}
              onChange={(val) => {
                setOpenDateVal(val)
                const close = periodForm.getFieldValue('closeDate') as ReturnType<typeof dayjs> | null
                if (val && close && close.isBefore(val)) {
                  periodForm.setFieldValue('closeDate', null)
                }
              }}
            />
          </Form.Item>
          <Form.Item name="closeDate" label="Date de fermeture" rules={[{ required: true }]}>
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
                  disabledMinutes: (h: number) =>
                    h === openDateVal.hour()
                      ? Array.from({ length: openDateVal.minute() + 1 }, (_, i) => i)
                      : [],
                }
              }}
            />
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  )
}
