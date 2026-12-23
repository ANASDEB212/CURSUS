import {
  Table, Card, Typography, Button, Tag, Space, Modal, Form,
  Input, InputNumber, Select, App, Alert, Descriptions, Spin,
} from 'antd'
import {
  PlusOutlined, EditOutlined, DeleteOutlined, ExclamationCircleOutlined,
} from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { semesterService } from '@/api/services/semester.service'
import { academicYearService } from '@/api/services/academicYear.service'
import type { Semester, CreateSemesterRequest, SemesterSummary } from '@/types/semester.types'
import type { AcademicYear } from '@/types/academicYear.types'

const { Title } = Typography

type ModalState = { open: boolean; record: Semester | null }

export default function SemesterList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [modal, setModal] = useState<ModalState>({ open: false, record: null })
  const [errorMsg, setErrorMsg] = useState<string | null>(null)
  const [form] = Form.useForm()

  const selectedYearId = Form.useWatch('academicYearId', form)

  // Delete confirmation state
  const [deleteTarget, setDeleteTarget] = useState<Semester | null>(null)
  const [summary, setSummary] = useState<SemesterSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(false)

  const { data: semesters = [], isLoading } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const { data: academicYears = [] } = useQuery({
    queryKey: ['academic-years'],
    queryFn: academicYearService.getAll,
  })

  const selectedYear: AcademicYear | undefined = academicYears.find((y) => y.id === selectedYearId)
  const today = new Date().toISOString().split('T')[0]
  const isCreate = !modal.record
  const minDate = selectedYear?.startDate
    ? (isCreate && today > selectedYear.startDate ? today : selectedYear.startDate)
    : (isCreate ? today : undefined)

  const createMutation = useMutation({
    mutationFn: (data: CreateSemesterRequest) => semesterService.create(data),
    onSuccess: () => {
      message.success('Semestre créé')
      qc.invalidateQueries({ queryKey: ['semesters'] })
      closeModal()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la création'
      setErrorMsg(msg)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: CreateSemesterRequest }) =>
      semesterService.update(id, data),
    onSuccess: () => {
      message.success('Semestre mis à jour')
      qc.invalidateQueries({ queryKey: ['semesters'] })
      closeModal()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la mise à jour'
      setErrorMsg(msg)
    },
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => semesterService.delete(id),
    onSuccess: () => {
      message.success('Semestre et toutes ses données supprimés')
      qc.invalidateQueries({ queryKey: ['semesters'] })
      setDeleteTarget(null)
      setSummary(null)
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const openCreate = () => {
    form.resetFields()
    setErrorMsg(null)
    setModal({ open: true, record: null })
  }

  const openEdit = (record: Semester) => {
    setErrorMsg(null)
    setModal({ open: true, record })
  }

  useEffect(() => {
    if (modal.open && modal.record) {
      form.setFieldsValue({
        name: modal.record.name,
        number: modal.record.number,
        academicYearId: modal.record.academicYearId,
        startDate: modal.record.startDate?.split('T')[0] ?? modal.record.startDate,
        endDate: modal.record.endDate?.split('T')[0] ?? modal.record.endDate,
      })
    }
  }, [modal, form])

  const closeModal = () => {
    form.resetFields()
    setErrorMsg(null)
    setModal({ open: false, record: null })
  }

  const handleSubmit = (values: CreateSemesterRequest) => {
    setErrorMsg(null)
    if (modal.record) {
      updateMutation.mutate({ id: modal.record.id, data: values })
    } else {
      createMutation.mutate(values)
    }
  }

  const handleDeleteClick = async (record: Semester) => {
    setDeleteTarget(record)
    setSummary(null)
    setSummaryLoading(true)
    try {
      const data = await semesterService.getSummary(record.id)
      setSummary(data)
    } catch {
      message.error('Impossible de charger le résumé')
      setDeleteTarget(null)
    } finally {
      setSummaryLoading(false)
    }
  }

  const handleDeleteCancel = () => {
    setDeleteTarget(null)
    setSummary(null)
  }

  const hasLinkedData = summary && (
    summary.moduleCount > 0 || summary.gradeCount > 0 ||
    summary.deliberationCount > 0 || summary.claimCount > 0 ||
    summary.absenceCount > 0
  )

  const sorted = [...semesters].sort((a, b) =>
    (a.academicYearLabel ?? '').localeCompare(b.academicYearLabel ?? '')
  )

  const columns = [
    {
      title: 'N°', dataIndex: 'number', key: 'number', width: 60,
      render: (v: number) => <Tag color="purple">S{v}</Tag>,
    },
    { title: 'Nom', dataIndex: 'name', key: 'name' },
    { title: 'Année académique', dataIndex: 'academicYearLabel', key: 'academicYearLabel', render: (v: string) => v ?? '—' },
    {
      title: 'Début', dataIndex: 'startDate', key: 'startDate',
      render: (v: string) => v ? String(v).split('T')[0] : '—',
    },
    {
      title: 'Fin', dataIndex: 'endDate', key: 'endDate',
      render: (v: string) => v ? String(v).split('T')[0] : '—',
    },
    {
      title: 'Actions', key: 'actions', width: 100,
      render: (_: unknown, r: Semester) => (
        <Space size="small">
          <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(r)} />
          <Button
            size="small"
            danger
            icon={<DeleteOutlined />}
            onClick={() => handleDeleteClick(r)}
          />
        </Space>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Semestres"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>Ajouter</Button>}
      />

      <Table
        dataSource={sorted}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 15 }}
        size="small"
      />

      {/* Delete confirmation modal */}
      <Modal
        open={!!deleteTarget}
        title={
          <span style={{ color: '#d4380d' }}>
            <ExclamationCircleOutlined style={{ marginRight: 8 }} />
            Supprimer le semestre &ldquo;{deleteTarget?.name}&rdquo;
          </span>
        }
        onCancel={handleDeleteCancel}
        onOk={() => deleteTarget && deleteMutation.mutate(deleteTarget.id)}
        okText="Confirmer la suppression"
        cancelText="Annuler"
        okButtonProps={{ danger: true, disabled: summaryLoading }}
        confirmLoading={deleteMutation.isPending}
        width={500}
      >
        {summaryLoading ? (
          <div style={{ textAlign: 'center', padding: 32 }}>
            <Spin tip="Chargement du résumé..." />
          </div>
        ) : summary && (
          <>
            {hasLinkedData && (
              <Alert
                type="error"
                showIcon
                message="Ce semestre contient des données liées qui seront définitivement supprimées"
                style={{ marginBottom: 16 }}
              />
            )}

            {hasLinkedData && (
              <Descriptions bordered size="small" column={1} style={{ marginBottom: 16 }}>
                {summary.moduleCount > 0 && (
                  <Descriptions.Item label="Modules">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.moduleCount}</span>
                  </Descriptions.Item>
                )}
                {summary.gradeCount > 0 && (
                  <Descriptions.Item label="Notes">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.gradeCount}</span>
                  </Descriptions.Item>
                )}
                {summary.deliberationCount > 0 && (
                  <Descriptions.Item label="Délibérations">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.deliberationCount}</span>
                  </Descriptions.Item>
                )}
                {summary.absenceCount > 0 && (
                  <Descriptions.Item label="Absences">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.absenceCount}</span>
                  </Descriptions.Item>
                )}
                {summary.claimCount > 0 && (
                  <Descriptions.Item label="Réclamations">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.claimCount}</span>
                  </Descriptions.Item>
                )}
              </Descriptions>
            )}

            <p style={{ margin: 0, color: '#595959' }}>
              Cette action est <strong>irréversible</strong>. Êtes-vous sûr de vouloir continuer ?
            </p>
          </>
        )}
      </Modal>

      {/* Create / Edit modal */}
      <Modal
        open={modal.open}
        title={modal.record ? 'Modifier le semestre' : 'Nouveau semestre'}
        onCancel={closeModal}
        onOk={() => form.submit()}
        okText={modal.record ? 'Modifier' : 'Créer'}
        confirmLoading={createMutation.isPending || updateMutation.isPending}
        destroyOnClose
      >
        {errorMsg && (
          <Alert type="error" message={errorMsg} showIcon style={{ marginBottom: 12 }} />
        )}
        <Form form={form} layout="vertical" onFinish={handleSubmit} style={{ marginTop: 8 }}>
          <Form.Item name="name" label="Nom" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Input placeholder="ex: Semestre 1 — 2024/2025" />
          </Form.Item>
          <Form.Item name="number" label="Numéro" rules={[{ required: true, message: 'Obligatoire' }]}>
            <InputNumber min={1} max={6} style={{ width: '100%' }} placeholder="1 à 6" />
          </Form.Item>
          <Form.Item name="academicYearId" label="Année académique" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Select placeholder="Choisir une année..." showSearch optionFilterProp="label"
              options={academicYears.map((y) => ({ value: y.id, label: y.label }))} />
          </Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item
              name="startDate"
              label="Date de début"
              rules={[{
                validator: (_, value) => {
                  if (!value || !selectedYear?.startDate || !selectedYear?.endDate) return Promise.resolve()
                  if (value < selectedYear.startDate || value > selectedYear.endDate) {
                    return Promise.reject(`Doit être entre ${selectedYear.startDate} et ${selectedYear.endDate}`)
                  }
                  return Promise.resolve()
                },
              }]}
            >
              <Input type="date" min={minDate} max={selectedYear?.endDate} />
            </Form.Item>
            <Form.Item
              name="endDate"
              label="Date de fin"
              rules={[{
                validator: (_, value) => {
                  if (!value || !selectedYear?.startDate || !selectedYear?.endDate) return Promise.resolve()
                  const startDate = form.getFieldValue('startDate')
                  if (startDate && value < startDate) return Promise.reject('Doit être après la date de début')
                  if (value < selectedYear.startDate || value > selectedYear.endDate) {
                    return Promise.reject(`Doit être entre ${selectedYear.startDate} et ${selectedYear.endDate}`)
                  }
                  return Promise.resolve()
                },
              }]}
            >
              <Input type="date" min={minDate} max={selectedYear?.endDate} />
            </Form.Item>
          </div>
          {selectedYear && (
            <div style={{ fontSize: 12, color: '#888', marginTop: -8 }}>
              Plage autorisée : {selectedYear.startDate} → {selectedYear.endDate}
            </div>
          )}
        </Form>
      </Modal>
    </Card>
  )
}
