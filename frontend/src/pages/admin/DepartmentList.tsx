import {
  Table, Card, Typography, Button, Tag, Space, Modal, Form, Input,
  Select, App, Alert, Descriptions, Spin, Popconfirm,
} from 'antd'
import { PlusOutlined, EditOutlined, DeleteOutlined, ExclamationCircleOutlined, UserDeleteOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { departmentService } from '@/api/services/department.service'
import { teacherService } from '@/api/services/teacher.service'
import { academicYearService } from '@/api/services/academicYear.service'
import type { Department, CreateDepartmentRequest, DepartmentSummary } from '@/types/department.types'

const { Title } = Typography

type ModalState = { open: boolean; record: Department | null }

export default function DepartmentList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [modal, setModal] = useState<ModalState>({ open: false, record: null })
  const [form] = Form.useForm()

  const [deleteTarget, setDeleteTarget] = useState<Department | null>(null)
  const [summary, setSummary] = useState<DepartmentSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(false)

  const { data: departments = [], isLoading } = useQuery({
    queryKey: ['departments'],
    queryFn: departmentService.getAll,
  })

  const { data: teachers = [] } = useQuery({
    queryKey: ['teachers'],
    queryFn: teacherService.getAll,
  })

  const { data: academicYears = [] } = useQuery({
    queryKey: ['academic-years'],
    queryFn: academicYearService.getAll,
  })

  const createMutation = useMutation({
    mutationFn: (data: CreateDepartmentRequest) => departmentService.create(data),
    onSuccess: () => {
      message.success('Filière créée')
      qc.invalidateQueries({ queryKey: ['departments'] })
      closeModal()
    },
    onError: () => message.error('Erreur lors de la création'),
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: CreateDepartmentRequest }) =>
      departmentService.update(id, data),
    onSuccess: () => {
      message.success('Filière mise à jour')
      qc.invalidateQueries({ queryKey: ['departments'] })
      closeModal()
    },
    onError: () => message.error('Erreur lors de la mise à jour'),
  })

  const removeHeadMutation = useMutation({
    mutationFn: (id: number) => departmentService.removeHeadTeacher(id),
    onSuccess: () => {
      message.success('Chef de filière retiré')
      qc.invalidateQueries({ queryKey: ['departments'] })
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la suppression du chef'
      message.error(msg)
    },
  })

  const deleteMutation = useMutation({
    mutationFn: departmentService.delete,
    onSuccess: () => {
      message.success('Filière et toutes ses données supprimées')
      qc.invalidateQueries({ queryKey: ['departments'] })
      qc.invalidateQueries({ queryKey: ['groups'] })
      qc.invalidateQueries({ queryKey: ['students'] })
      setDeleteTarget(null)
      setSummary(null)
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const handleDeleteClick = async (record: Department) => {
    setDeleteTarget(record)
    setSummary(null)
    setSummaryLoading(true)
    try {
      const data = await departmentService.getSummary(record.id)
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

  const hasLinkedData = summary && (summary.groupCount > 0 || summary.studentCount > 0)

  const openCreate = () => {
    form.resetFields()
    setModal({ open: true, record: null })
  }

  const openEdit = (record: Department) => {
    setModal({ open: true, record })
  }

  useEffect(() => {
    if (modal.open && modal.record) {
      form.setFieldsValue({
        name: modal.record.name,
        code: modal.record.code,
        academicYearId: modal.record.academicYearId,
        headTeacherId: modal.record.headTeacherId ?? null,
      })
    }
  }, [modal, form])

  const closeModal = () => {
    form.resetFields()
    setModal({ open: false, record: null })
  }

  const handleSubmit = (values: CreateDepartmentRequest) => {
    if (modal.record) {
      updateMutation.mutate({ id: modal.record.id, data: values })
    } else {
      createMutation.mutate(values)
    }
  }

  const columns = [
    {
      title: 'Code', dataIndex: 'code', key: 'code', width: 100,
      render: (v: string) => <Tag color="blue">{v}</Tag>,
    },
    { title: 'Nom', dataIndex: 'name', key: 'name' },
    { title: 'Année académique', dataIndex: 'academicYearLabel', key: 'academicYearLabel' },
    {
      title: 'Chef de filière', dataIndex: 'headTeacherName', key: 'headTeacherName',
      render: (v: string) => v ? <Tag color="green">{v}</Tag> : '—',
    },
    {
      title: 'Actions', key: 'actions', width: 150,
      render: (_: unknown, r: Department) => (
        <Space size="small">
          <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(r)} />
          {r.headTeacherId && (
            <Popconfirm
              title="Retirer le chef de filière ?"
              description="Le rôle de l'enseignant sera ramené à Enseignant."
              onConfirm={() => removeHeadMutation.mutate(r.id)}
              okText="Oui" cancelText="Non"
            >
              <Button
                size="small"
                icon={<UserDeleteOutlined />}
                loading={removeHeadMutation.isPending}
              />
            </Popconfirm>
          )}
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
        title="Filières"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>Ajouter</Button>}
      />

      <Table
        dataSource={departments}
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
            Supprimer la filière &ldquo;{deleteTarget?.name}&rdquo;
          </span>
        }
        onCancel={handleDeleteCancel}
        onOk={() => deleteTarget && deleteMutation.mutate(deleteTarget.id)}
        okText="Confirmer la suppression"
        cancelText="Annuler"
        okButtonProps={{ danger: true, disabled: summaryLoading }}
        confirmLoading={deleteMutation.isPending}
        width={520}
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
                message="Toutes les données liées seront définitivement supprimées"
                style={{ marginBottom: 16 }}
              />
            )}

            {hasLinkedData && (
              <Descriptions bordered size="small" column={1} style={{ marginBottom: 16 }}>
                {summary.groupCount > 0 && (
                  <Descriptions.Item label="Groupes (classes)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.groupCount}</span>
                  </Descriptions.Item>
                )}
                {summary.studentCount > 0 && (
                  <Descriptions.Item label="Étudiants (et leurs comptes)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.studentCount}</span>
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
        title={modal.record ? 'Modifier la filière' : 'Nouvelle filière'}
        onCancel={closeModal}
        onOk={() => form.submit()}
        okText={modal.record ? 'Modifier' : 'Créer'}
        confirmLoading={createMutation.isPending || updateMutation.isPending}
        destroyOnClose
      >
        <Form form={form} layout="vertical" onFinish={handleSubmit} style={{ marginTop: 16 }}>
          <Form.Item name="code" label="Code" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Input placeholder="ex: IAGI" maxLength={10} />
          </Form.Item>
          <Form.Item name="name" label="Nom" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Input placeholder="ex: Informatique Appliquée à la Gestion" />
          </Form.Item>
          <Form.Item name="academicYearId" label="Année académique" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Select placeholder="Sélectionner une année" showSearch optionFilterProp="label"
              options={academicYears.map(y => ({ value: y.id, label: y.label }))} />
          </Form.Item>
          <Form.Item name="headTeacherId" label="Chef de filière" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Select
              placeholder="Sélectionner un enseignant"
              showSearch
              optionFilterProp="label"
              options={teachers.map(t => ({
                value: t.id,
                label: `${t.firstName} ${t.lastName}`,
              }))}
            />
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  )
}
