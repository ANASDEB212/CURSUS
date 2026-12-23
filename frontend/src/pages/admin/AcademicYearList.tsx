import {
  Table, Card, Typography, Button, Tag, Space, App,
  Modal, Form, Input, Alert, Descriptions, Spin, Popconfirm,
} from 'antd'
import {
  PlusOutlined, CheckCircleOutlined, DeleteOutlined, ExclamationCircleOutlined, EditOutlined,
} from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { academicYearService } from '@/api/services/academicYear.service'
import { AcademicYearStatus } from '@/types/enums'
import type { AcademicYear, AcademicYearSummary } from '@/types/academicYear.types'

const { Title } = Typography

const statusColor: Record<string, string> = {
  [AcademicYearStatus.UPCOMING]: 'default',
  [AcademicYearStatus.ACTIVE]: 'success',
  [AcademicYearStatus.ARCHIVED]: 'warning',
}

const today = new Date().toISOString().split('T')[0]

export default function AcademicYearList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [createOpen, setCreateOpen] = useState(false)
  const [editTarget, setEditTarget] = useState<AcademicYear | null>(null)
  const [form] = Form.useForm()
  const [editForm] = Form.useForm()

  const [deleteTarget, setDeleteTarget] = useState<AcademicYear | null>(null)
  const [summary, setSummary] = useState<AcademicYearSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(false)

  const { data: years = [], isLoading } = useQuery({
    queryKey: ['academic-years'],
    queryFn: academicYearService.getAll,
  })

  const createMutation = useMutation({
    mutationFn: (data: { label: string; startDate: string; endDate: string }) =>
      academicYearService.create(data),
    onSuccess: () => {
      message.success('Année académique créée')
      qc.invalidateQueries({ queryKey: ['academic-years'] })
      setCreateOpen(false)
      form.resetFields()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la création'
      message.error(msg)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: { label: string; startDate: string; endDate: string } }) =>
      academicYearService.update(id, data),
    onSuccess: () => {
      message.success('Année académique modifiée')
      qc.invalidateQueries({ queryKey: ['academic-years'] })
      setEditTarget(null)
      editForm.resetFields()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la modification'
      message.error(msg)
    },
  })

  const activateMutation = useMutation({
    mutationFn: (id: number) => academicYearService.activate(id),
    onSuccess: () => {
      message.success('Année académique activée')
      qc.invalidateQueries({ queryKey: ['academic-years'] })
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? "Erreur lors de l'activation"
      message.error(msg)
    },
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => academicYearService.delete(id),
    onSuccess: () => {
      message.success('Année académique et toutes ses données supprimées')
      qc.invalidateQueries({ queryKey: ['academic-years'] })
      qc.invalidateQueries({ queryKey: ['groups'] })
      qc.invalidateQueries({ queryKey: ['students'] })
      setDeleteTarget(null)
      setSummary(null)
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la suppression'
      message.error(msg)
    },
  })

  const handleDeleteClick = async (record: AcademicYear) => {
    setDeleteTarget(record)
    setSummary(null)
    setSummaryLoading(true)
    try {
      const data = await academicYearService.getSummary(record.id)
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
    summary.groupCount > 0 || summary.studentCount > 0 ||
    summary.semesterCount > 0 || summary.moduleCount > 0 ||
    summary.gradeCount > 0 || summary.deliberationCount > 0 ||
    summary.claimCount > 0
  )

  const isActive = deleteTarget?.status === AcademicYearStatus.ACTIVE

  const sorted = [...years].sort((a, b) => (a.label ?? '').localeCompare(b.label ?? ''))

  const columns = [
    { title: 'Label', dataIndex: 'label', key: 'label' },
    {
      title: 'Début', dataIndex: 'startDate', key: 'startDate',
      render: (v: string) => v?.split('T')[0] ?? v,
    },
    {
      title: 'Fin', dataIndex: 'endDate', key: 'endDate',
      render: (v: string) => v?.split('T')[0] ?? v,
    },
    {
      title: 'Statut', dataIndex: 'status', key: 'status',
      render: (v: string) => <Tag color={statusColor[v] ?? 'default'}>{v}</Tag>,
    },
    {
      title: 'Actions', key: 'actions', width: 180,
      render: (_: unknown, r: AcademicYear) => (
        <Space>
          {r.status !== AcademicYearStatus.ACTIVE && (
            <Popconfirm
              title="Activer cette année académique ?"
              description="L'année active actuelle sera archivée."
              onConfirm={() => activateMutation.mutate(r.id)}
              okText="Oui" cancelText="Non"
            >
              <Button size="small" icon={<CheckCircleOutlined />}>
                Activer
              </Button>
            </Popconfirm>
          )}
          <Button
            size="small"
            icon={<EditOutlined />}
            onClick={() => {
              setEditTarget(r)
              editForm.setFieldsValue({
                label: r.label,
                startDate: r.startDate?.split('T')[0] ?? r.startDate,
                endDate: r.endDate?.split('T')[0] ?? r.endDate,
              })
            }}
          >
            Modifier
          </Button>
          <Button
            danger
            size="small"
            icon={<DeleteOutlined />}
            onClick={() => handleDeleteClick(r)}
          >
            Supprimer
          </Button>
        </Space>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Années Académiques"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>Ajouter</Button>}
      />

      <Table
        dataSource={sorted}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        size="small"
        pagination={false}
      />

      {/* Delete confirmation modal */}
      <Modal
        open={!!deleteTarget}
        title={
          <span style={{ color: '#d4380d' }}>
            <ExclamationCircleOutlined style={{ marginRight: 8 }} />
            Supprimer l&apos;année &ldquo;{deleteTarget?.label}&rdquo;
          </span>
        }
        onCancel={handleDeleteCancel}
        onOk={() => deleteTarget && deleteMutation.mutate(deleteTarget.id)}
        okText="Confirmer la suppression"
        cancelText="Annuler"
        okButtonProps={{ danger: true, disabled: summaryLoading }}
        confirmLoading={deleteMutation.isPending}
        width={540}
      >
        {summaryLoading ? (
          <div style={{ textAlign: 'center', padding: 32 }}>
            <Spin tip="Chargement du résumé..." />
          </div>
        ) : summary && (
          <>
            {isActive && (
              <Alert
                type="error"
                showIcon
                message="Cette année est actuellement ACTIVE"
                description="La supprimer désactivera l'année en cours du système."
                style={{ marginBottom: 12 }}
              />
            )}

            {hasLinkedData && (
              <Alert
                type="error"
                showIcon
                message="Toutes les données liées seront définitivement supprimées"
                style={{ marginBottom: 16 }}
              />
            )}

            {hasLinkedData && (
              <Descriptions bordered size="small" column={1} style={{ marginBottom: 16 }}>
                {summary.groupCount > 0 && (
                  <Descriptions.Item label="Groupes">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.groupCount}</span>
                  </Descriptions.Item>
                )}
                {summary.studentCount > 0 && (
                  <Descriptions.Item label="Étudiants (et leurs comptes)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.studentCount}</span>
                  </Descriptions.Item>
                )}
                {summary.semesterCount > 0 && (
                  <Descriptions.Item label="Semestres">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.semesterCount}</span>
                  </Descriptions.Item>
                )}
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

      {/* Create modal */}
      <Modal
        open={createOpen}
        title="Nouvelle année académique"
        onCancel={() => { setCreateOpen(false); form.resetFields() }}
        onOk={() => form.submit()}
        okText="Créer"
        confirmLoading={createMutation.isPending}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={(v) => createMutation.mutate(v)}
          style={{ marginTop: 16 }}
        >
          <Form.Item name="label" label="Label" rules={[{ required: true }]}>
            <Input placeholder="ex: 2024/2025" />
          </Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="startDate" label="Date de début" rules={[{ required: true }]}>
              <Input type="date" min={today} />
            </Form.Item>
            <Form.Item
              name="endDate"
              label="Date de fin"
              rules={[
                { required: true },
                {
                  validator: (_, value) => {
                    const start = form.getFieldValue('startDate')
                    if (start && value && value < start)
                      return Promise.reject('Doit être après la date de début')
                    return Promise.resolve()
                  },
                },
              ]}
            >
              <Input type="date" min={today} />
            </Form.Item>
          </div>
        </Form>
      </Modal>

      {/* Edit modal */}
      <Modal
        open={!!editTarget}
        title={`Modifier — ${editTarget?.label}`}
        onCancel={() => { setEditTarget(null); editForm.resetFields() }}
        onOk={() => editForm.submit()}
        okText="Enregistrer"
        confirmLoading={updateMutation.isPending}
      >
        <Form
          form={editForm}
          layout="vertical"
          onFinish={(v) => editTarget && updateMutation.mutate({ id: editTarget.id, data: v })}
          style={{ marginTop: 16 }}
        >
          <Form.Item name="label" label="Label" rules={[{ required: true }]}>
            <Input placeholder="ex: 2024/2025" />
          </Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="startDate" label="Date de début" rules={[{ required: true }]}>
              <Input type="date" min={today} />
            </Form.Item>
            <Form.Item
              name="endDate"
              label="Date de fin"
              rules={[
                { required: true },
                {
                  validator: (_, value) => {
                    const start = editForm.getFieldValue('startDate')
                    if (start && value && value < start)
                      return Promise.reject('Doit être après la date de début')
                    return Promise.resolve()
                  },
                },
              ]}
            >
              <Input type="date" min={today} />
            </Form.Item>
          </div>
        </Form>
      </Modal>
    </Card>
  )
}
