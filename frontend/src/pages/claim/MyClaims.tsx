import {
  Card, Table, Tag, Typography, Button, Modal, Form,
  Select, InputNumber, Input, message, Alert,
} from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { claimService } from '@/api/services/claim.service'
import { studentService } from '@/api/services/student.service'
import { gradeService } from '@/api/services/grade.service'
import { semesterService } from '@/api/services/semester.service'
import type { Claim, ClaimRequest } from '@/types/claim.types'
import type { Grade } from '@/types/grade.types'
import { ClaimStatus, ClaimType, GradePeriodType } from '@/types/enums'

const { Title } = Typography

const statusColor: Record<ClaimStatus, string> = {
  [ClaimStatus.PENDING]: 'default',
  [ClaimStatus.UNDER_REVIEW]: 'processing',
  [ClaimStatus.ACCEPTED]: 'success',
  [ClaimStatus.REJECTED]: 'error',
  [ClaimStatus.CONFIRMED]: 'success',
  [ClaimStatus.REJECTED_FINAL]: 'error',
  [ClaimStatus.CLOSED]: 'default',
}

const claimTypeLabel: Record<string, string> = {
  CC: 'Contrôle Continu',
  TP: 'Travaux Pratiques',
  EF: 'Examen Final',
  NF_CALCUL: 'Erreur de calcul NF',
}

export default function MyClaims() {
  const qc = useQueryClient()
  const [open, setOpen] = useState(false)
  const [form] = Form.useForm()
  const [selectedGrade, setSelectedGrade] = useState<Grade | null>(null)
  const [selectedSemesterId, setSelectedSemesterId] = useState<number | null>(null)

  const { data: myStudent, isError } = useQuery({
    queryKey: ['my-student'],
    queryFn: studentService.getMe,
  })

  const { data: myGrades = [] } = useQuery({
    queryKey: ['my-grades', myStudent?.id],
    queryFn: () => gradeService.getByStudent(myStudent!.id),
    enabled: !!myStudent?.id,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const { data: claims = [], isLoading } = useQuery({
    queryKey: ['my-claims'],
    queryFn: claimService.getMy,
  })

  const { data: activePeriods = [] } = useQuery({
    queryKey: ['claim-periods-active'],
    queryFn: claimService.getActivePeriods,
    enabled: open,
    refetchInterval: open ? 30_000 : false,
  })

  const submitMutation = useMutation({
    mutationFn: (data: ClaimRequest) => claimService.submit(data),
    onSuccess: () => {
      message.success('Réclamation soumise avec succès')
      qc.invalidateQueries({ queryKey: ['my-claims'] })
      setOpen(false)
      form.resetFields()
      setSelectedGrade(null)
      setSelectedSemesterId(null)
    },
    onError: (e: any) => {
      const msg: string = e?.response?.data?.message ?? ''
      if (msg.toLowerCase().includes('no active') || msg.toLowerCase().includes('claim period')) {
        message.warning('La période de réclamation est terminée. Vous ne pouvez plus soumettre de réclamation pour cette session.')
        qc.invalidateQueries({ queryKey: ['claim-periods-active'] })
        form.setFieldValue('periodType', undefined)
        setSelectedSemesterId((prev) => prev) // force re-render filteredPeriodTypes
      } else {
        message.error(msg || 'Erreur lors de la soumission')
      }
    },
  })

  const handleGradeChange = (gradeId: number) => {
    const grade = (myGrades as Grade[]).find((g) => g.id === gradeId) ?? null
    setSelectedGrade(grade)
    form.setFieldsValue({ moduleId: grade?.moduleId, periodType: undefined })
  }

  const handleSemesterChange = (semId: number) => {
    setSelectedSemesterId(semId)
    form.setFieldsValue({ periodType: undefined })
    // Auto-select if only one period type is available (after NORMAL-first constraint)
    const allTypes = (activePeriods as import('@/types/claim.types').ClaimPeriod[])
      .filter((p) => p.semesterId === semId)
      .map((p) => p.type)
    const hasNormal = allTypes.includes(GradePeriodType.NORMAL)
    const filtered = allTypes.filter((t) => t !== GradePeriodType.RETAKE || hasNormal)
    if (filtered.length === 1) {
      form.setFieldsValue({ periodType: filtered[0] })
    }
  }

  const availablePeriodTypes = selectedSemesterId
    ? (activePeriods as import('@/types/claim.types').ClaimPeriod[])
        .filter((p) => p.semesterId === selectedSemesterId)
        .map((p) => p.type)
    : []

  const normalClaimActive = availablePeriodTypes.includes(GradePeriodType.NORMAL)
  const filteredPeriodTypes = availablePeriodTypes.filter(
    (t) => t !== GradePeriodType.RETAKE || normalClaimActive
  )

  const closeModal = () => {
    setOpen(false)
    form.resetFields()
    setSelectedGrade(null)
    setSelectedSemesterId(null)
  }

  const columns = [
    { title: 'Module', dataIndex: 'moduleName', key: 'moduleName' },
    {
      title: 'Type', dataIndex: 'type', key: 'type',
      render: (v: string) => <Tag>{claimTypeLabel[v] ?? v}</Tag>,
    },
    { title: 'Description', dataIndex: 'description', key: 'description', ellipsis: true },
    {
      title: 'Note demandée', dataIndex: 'requestedGrade', key: 'requestedGrade',
      render: (v: number) => v != null ? `${v} / 20` : '—',
    },
    {
      title: 'Statut', dataIndex: 'status', key: 'status',
      render: (v: ClaimStatus) => <Tag color={statusColor[v]}>{v}</Tag>,
    },
    {
      title: 'Date', dataIndex: 'createdAt', key: 'createdAt',
      render: (v: string) => v?.split('T')[0] ?? '—',
    },
  ]

  if (isError) return (
    <Alert
      type="error"
      message="Compte non lié à un dossier étudiant"
      style={{ maxWidth: 500, margin: '40px auto' }}
    />
  )

  return (
    <Card>
      <PageHeader
        title="Mes Réclamations"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={() => setOpen(true)}>Nouvelle réclamation</Button>}
      />

      <Table
        dataSource={claims as Claim[]}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 10 }}
        size="small"
      />

      <Modal
        open={open}
        title="Soumettre une réclamation"
        onCancel={closeModal}
        onOk={() => form.submit()}
        okText="Soumettre"
        confirmLoading={submitMutation.isPending}
        width={520}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={(v) => submitMutation.mutate(v)}
          style={{ marginTop: 16 }}
        >
          <Form.Item name="gradeId" label="Note concernée" rules={[{ required: true }]}>
            <Select
              placeholder="Sélectionner une note..."
              onChange={handleGradeChange}
              showSearch
              filterOption={(input, option) =>
                String(option?.children ?? '').toLowerCase().includes(input.toLowerCase())
              }
            >
              {(myGrades as Grade[]).map((g) => (
                <Select.Option key={g.id} value={g.id}>
                  {g.moduleName} ({g.moduleCode}) — NF: {g.nfFinal ?? '—'}
                </Select.Option>
              ))}
            </Select>
          </Form.Item>

          {selectedGrade && (
            <div style={{
              background: '#f5f5f5', borderRadius: 6, padding: '8px 12px',
              marginBottom: 16, fontSize: 13, color: '#555',
            }}>
              CC : {selectedGrade.ccGrade ?? '—'} &nbsp;|&nbsp;
              TP : {selectedGrade.tpGrade ?? '—'} &nbsp;|&nbsp;
              EF : {selectedGrade.efGrade ?? '—'} &nbsp;|&nbsp;
              NF Normal : {selectedGrade.nfNormal ?? '—'} &nbsp;|&nbsp;
              <strong>NF Final : {selectedGrade.nfFinal ?? '—'}</strong>
            </div>
          )}

          <Form.Item name="semesterId" label="Semestre" rules={[{ required: true }]}>
            <Select placeholder="Sélectionner un semestre..." onChange={handleSemesterChange}>
              {semesters.map((s) => (
                <Select.Option key={s.id} value={s.id}>{s.name}</Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item name="periodType" label="Session" rules={[{ required: true, message: 'Choisir la session' }]}>
            <Select
              placeholder={
                !selectedSemesterId
                  ? 'Sélectionnez d\'abord un semestre'
                  : filteredPeriodTypes.length === 0
                  ? 'Aucune période de réclamation active pour ce semestre'
                  : 'Choisir la session...'
              }
              disabled={!selectedSemesterId || filteredPeriodTypes.length === 0}
            >
              {filteredPeriodTypes.includes(GradePeriodType.NORMAL) && (
                <Select.Option value={GradePeriodType.NORMAL}>Normale</Select.Option>
              )}
              {filteredPeriodTypes.includes(GradePeriodType.RETAKE) && (
                <Select.Option value={GradePeriodType.RETAKE}>Rattrapage</Select.Option>
              )}
            </Select>
          </Form.Item>

          <Form.Item name="type" label="Type de réclamation" rules={[{ required: true }]}>
            <Select placeholder="Type...">
              {Object.values(ClaimType).map((t) => (
                <Select.Option key={t} value={t}>{claimTypeLabel[t] ?? t}</Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item name="description" label="Description" rules={[{ required: true }]}>
            <Input.TextArea
              {...({ rows: 3, placeholder: 'Expliquez la raison de votre réclamation...' } as any)}
            />
          </Form.Item>

          <Form.Item name="requestedGrade" label="Note demandée (optionnel)">
            <InputNumber
              min={0} max={20} step={0.25} style={{ width: '100%' }}
              placeholder="Note que vous estimez correcte"
            />
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  )
}
