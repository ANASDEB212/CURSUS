import {
  Card, Table, Typography, Button, Modal, Form,
  Select, Input, message, Tag, Alert, Descriptions, Spin,
} from 'antd'
import { PlusOutlined, DeleteOutlined, ExclamationCircleOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { groupService } from '@/api/services/group.service'
import { departmentService } from '@/api/services/department.service'
import { academicYearService } from '@/api/services/academicYear.service'
import type { Group, CreateGroupRequest, GroupSummary } from '@/types/group.types'

const { Title } = Typography

export default function GroupList() {
  const qc = useQueryClient()
  const [createOpen, setCreateOpen] = useState(false)
  const [form] = Form.useForm()

  const [deleteTarget, setDeleteTarget] = useState<Group | null>(null)
  const [summary, setSummary] = useState<GroupSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(false)

  const { data: groups = [], isLoading } = useQuery({
    queryKey: ['groups'],
    queryFn: groupService.getAll,
  })

  const { data: departments = [] } = useQuery({
    queryKey: ['departments'],
    queryFn: departmentService.getAll,
  })

  const { data: academicYears = [] } = useQuery({
    queryKey: ['academic-years'],
    queryFn: academicYearService.getAll,
  })

  const createMutation = useMutation({
    mutationFn: (data: CreateGroupRequest) => groupService.create(data),
    onSuccess: () => {
      message.success('Groupe créé')
      qc.invalidateQueries({ queryKey: ['groups'] })
      setCreateOpen(false)
      form.resetFields()
    },
    onError: () => message.error('Erreur lors de la création'),
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => groupService.delete(id),
    onSuccess: () => {
      message.success('Groupe et toutes ses données supprimés')
      qc.invalidateQueries({ queryKey: ['groups'] })
      qc.invalidateQueries({ queryKey: ['students'] })
      setDeleteTarget(null)
      setSummary(null)
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const handleDeleteClick = async (record: Group) => {
    setDeleteTarget(record)
    setSummary(null)
    setSummaryLoading(true)
    try {
      const data = await groupService.getSummary(record.id)
      setSummary(data)
    } catch {
      message.error('Impossible de charger le résumé du groupe')
      setDeleteTarget(null)
    } finally {
      setSummaryLoading(false)
    }
  }

  const handleDeleteConfirm = () => {
    if (deleteTarget) deleteMutation.mutate(deleteTarget.id)
  }

  const handleDeleteCancel = () => {
    setDeleteTarget(null)
    setSummary(null)
  }

  const hasLinkedData = summary && (
    summary.studentCount > 0 ||
    summary.gradeCount > 0 ||
    summary.deliberationCount > 0 ||
    summary.absenceCount > 0 ||
    summary.claimCount > 0
  )

  const sorted = [...(groups as Group[])].sort((a, b) =>
    (a.departmentName ?? '').localeCompare(b.departmentName ?? '')
  )

  const columns = [
    { title: 'Nom', dataIndex: 'name', key: 'name', sorter: (a: Group, b: Group) => a.name.localeCompare(b.name) },
    {
      title: 'Filière',
      dataIndex: 'departmentName',
      key: 'departmentName',
      render: (v: string) => v ? <Tag color="blue">{v}</Tag> : '—',
    },
    {
      title: 'Année académique',
      dataIndex: 'academicYearLabel',
      key: 'academicYearLabel',
      render: (v: string) => v ?? '—',
    },
    {
      title: 'Actions',
      key: 'actions',
      render: (_: unknown, record: Group) => (
        <Button
          danger
          size="small"
          icon={<DeleteOutlined />}
          onClick={() => handleDeleteClick(record)}
        >
          Supprimer
        </Button>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Groupes"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>Ajouter un groupe</Button>}
      />

      <Table
        dataSource={sorted}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 10 }}
        size="small"
      />

      {/* Delete confirmation modal */}
      <Modal
        open={!!deleteTarget}
        title={
          <span style={{ color: '#d4380d' }}>
            <ExclamationCircleOutlined style={{ marginRight: 8 }} />
            Supprimer le groupe &ldquo;{deleteTarget?.name}&rdquo;
          </span>
        }
        onCancel={handleDeleteCancel}
        onOk={handleDeleteConfirm}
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
                message="Ce groupe contient des données liées qui seront définitivement supprimées"
                style={{ marginBottom: 16 }}
              />
            )}

            {hasLinkedData && (
              <Descriptions
                bordered
                size="small"
                column={1}
                style={{ marginBottom: 16 }}
              >
                {summary.studentCount > 0 && (
                  <Descriptions.Item label="Étudiants (et leurs comptes)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.studentCount}
                    </span>
                  </Descriptions.Item>
                )}
                {summary.gradeCount > 0 && (
                  <Descriptions.Item label="Notes">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.gradeCount}
                    </span>
                  </Descriptions.Item>
                )}
                {summary.deliberationCount > 0 && (
                  <Descriptions.Item label="Délibérations">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.deliberationCount}
                    </span>
                  </Descriptions.Item>
                )}
                {summary.absenceCount > 0 && (
                  <Descriptions.Item label="Absences">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.absenceCount}
                    </span>
                  </Descriptions.Item>
                )}
                {summary.claimCount > 0 && (
                  <Descriptions.Item label="Réclamations">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.claimCount}
                    </span>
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
        title="Nouveau groupe"
        onCancel={() => { setCreateOpen(false); form.resetFields() }}
        onOk={() => form.submit()}
        okText="Créer"
        confirmLoading={createMutation.isPending}
        width={460}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={(v) => createMutation.mutate(v)}
          style={{ marginTop: 16 }}
        >
          <Form.Item name="name" label="Nom du groupe" rules={[{ required: true }]}>
            <Input placeholder="Ex: G1, G2, A1..." />
          </Form.Item>

          <Form.Item name="departmentId" label="Filière" rules={[{ required: true }]}>
            <Select placeholder="Sélectionner une filière...">
              {departments.map((d) => (
                <Select.Option key={d.id} value={d.id}>{d.name}</Select.Option>
              ))}
            </Select>
          </Form.Item>

          <Form.Item name="academicYearId" label="Année académique" rules={[{ required: true }]}>
            <Select placeholder="Sélectionner une année...">
              {academicYears.map((y) => (
                <Select.Option key={y.id} value={y.id}>{y.label}</Select.Option>
              ))}
            </Select>
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  )
}
