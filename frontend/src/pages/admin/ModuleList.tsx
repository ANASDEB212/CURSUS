import {
  Table, Card, Typography, Button, Tag, Space, Modal, Form,
  Input, InputNumber, Select, Switch, Popconfirm, Tooltip, Alert, App,
} from 'antd'
import { PlusOutlined, EditOutlined, DeleteOutlined, SearchOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { moduleService } from '@/api/services/module.service'
import { departmentService } from '@/api/services/department.service'
import { semesterService } from '@/api/services/semester.service'
import { teacherModuleService } from '@/api/services/teacherModule.service'
import type { Module, CreateModuleRequest } from '@/types/module.types'
import type { TeacherModuleAssignment } from '@/types/teacher.types'

const { Title, Text } = Typography

type ModalState = { open: boolean; record: Module | null }

export default function ModuleList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const [modal, setModal] = useState<ModalState>({ open: false, record: null })
  const [search, setSearch] = useState('')
  const [errorMsg, setErrorMsg] = useState<string | null>(null)
  const [form] = Form.useForm()

  const hasTp = Form.useWatch('hasTp', form) ?? false
  const coefCc = Form.useWatch('coefCc', form) ?? 0
  const coefTp = Form.useWatch('coefTp', form) ?? 0
  const coefEf = Form.useWatch('coefEf', form) ?? 0

  const sum = hasTp
    ? Math.round((coefCc + coefTp + coefEf) * 100) / 100
    : Math.round((coefCc + coefEf) * 100) / 100

  const sumOk = sum === 1.0

  const { data: modules = [], isLoading } = useQuery({
    queryKey: ['modules'],
    queryFn: moduleService.getAll,
  })

  const { data: departments = [] } = useQuery({
    queryKey: ['departments'],
    queryFn: departmentService.getAll,
  })

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: semesterService.getAll,
  })

  const { data: allAssignments = [] } = useQuery({
    queryKey: ['teacher-modules'],
    queryFn: teacherModuleService.getAll,
  })

  const assignmentsByModule = allAssignments.reduce<Map<number, TeacherModuleAssignment[]>>(
    (acc, a) => {
      const list = acc.get(a.moduleId) ?? []
      acc.set(a.moduleId, [...list, a])
      return acc
    },
    new Map()
  )

  const createMutation = useMutation({
    mutationFn: (data: CreateModuleRequest) => moduleService.create(data),
    onSuccess: () => {
      message.success('Module créé')
      qc.invalidateQueries({ queryKey: ['modules'] })
      closeModal()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la création'
      setErrorMsg(msg)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: Partial<CreateModuleRequest> }) =>
      moduleService.update(id, data),
    onSuccess: () => {
      message.success('Module mis à jour')
      qc.invalidateQueries({ queryKey: ['modules'] })
      closeModal()
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la mise à jour'
      setErrorMsg(msg)
    },
  })

  const deleteMutation = useMutation({
    mutationFn: moduleService.delete,
    onSuccess: () => {
      message.success('Module supprimé')
      qc.invalidateQueries({ queryKey: ['modules'] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const openCreate = () => {
    form.resetFields()
    form.setFieldsValue({ hasTp: false, coefCc: 0.3, coefEf: 0.7, coefModule: 1 })
    setErrorMsg(null)
    setModal({ open: true, record: null })
  }

  const openEdit = (record: Module) => {
    setErrorMsg(null)
    setModal({ open: true, record })
  }

  useEffect(() => {
    if (modal.open && modal.record) {
      form.setFieldsValue(modal.record)
    }
  }, [modal, form])

  const closeModal = () => {
    form.resetFields()
    setErrorMsg(null)
    setModal({ open: false, record: null })
  }

  const handleSubmit = (values: CreateModuleRequest) => {
    if (!sumOk) return
    setErrorMsg(null)
    if (!values.hasTp) values.coefTp = 0
    if (modal.record) {
      updateMutation.mutate({ id: modal.record.id, data: values })
    } else {
      createMutation.mutate(values)
    }
  }

  const displayed = modules
    .filter((m) => {
      const q = search.toLowerCase()
      return !q || (m.code ?? '').toLowerCase().includes(q)
    })
    .sort((a, b) => {
      const semA = a.semesterName ?? ''
      const semB = b.semesterName ?? ''
      if (semA !== semB) return semA.localeCompare(semB)
      return (b.coefModule ?? 0) - (a.coefModule ?? 0)
    })

  const columns = [
    {
      title: 'Code', dataIndex: 'code', key: 'code', width: 90,
      render: (v: string) => <Tag color="geekblue">{v}</Tag>,
    },
    { title: 'Nom', dataIndex: 'name', key: 'name' },
    { title: 'Filière', dataIndex: 'departmentName', key: 'departmentName', render: (v: string) => v ?? '—' },
    { title: 'Semestre', dataIndex: 'semesterName', key: 'semesterName', render: (v: string) => v ?? '—' },
    {
      title: 'Coef module', dataIndex: 'coefModule', key: 'coefModule', width: 90,
      render: (v: number) => <Tag>{v}</Tag>,
    },
    {
      title: 'CC / TP / EF', key: 'coefs', width: 130,
      render: (_: unknown, r: Module) => (
        <span style={{ fontSize: 12, color: '#666' }}>
          {r.coefCc} / {r.hasTp ? r.coefTp : '—'} / {r.coefEf}
        </span>
      ),
    },
    {
      title: 'TP', dataIndex: 'hasTp', key: 'hasTp', width: 60,
      render: (v: boolean) => v ? <Tag color="green">Oui</Tag> : <Tag>Non</Tag>,
    },
    {
      title: 'Enseignant(s)', key: 'teachers',
      render: (_: unknown, r: Module) => {
        const list = assignmentsByModule.get(r.id) ?? []
        if (list.length === 0) return <Tag color="default">Non assigné</Tag>
        const uniqueTeachers = list.reduce<{ id: number; name: string; groups: string[] }[]>((acc, a) => {
          const existing = acc.find((t) => t.id === a.teacherId)
          if (existing) { existing.groups.push(a.groupName) }
          else acc.push({ id: a.teacherId, name: `${a.teacherFirstName} ${a.teacherLastName}`, groups: [a.groupName] })
          return acc
        }, [])
        return (
          <Space size={4} wrap>
            {uniqueTeachers.map((t) => (
              <Tooltip key={t.id} title={t.groups.join(', ')}>
                <Tag color="blue" style={{ cursor: 'default' }}>{t.name}</Tag>
              </Tooltip>
            ))}
          </Space>
        )
      },
    },
    {
      title: 'Actions', key: 'actions', width: 100,
      render: (_: unknown, r: Module) => (
        <Space size="small">
          <Button size="small" icon={<EditOutlined />} onClick={() => openEdit(r)} />
          <Popconfirm
            title="Supprimer ce module ?"
            onConfirm={() => deleteMutation.mutate(r.id)}
            okText="Oui" cancelText="Non"
          >
            <Button size="small" danger icon={<DeleteOutlined />} />
          </Popconfirm>
        </Space>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Modules"
        extra={<Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>Ajouter</Button>}
      />

      <Input
        placeholder="Rechercher par code..."
        prefix={<SearchOutlined />}
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        style={{ marginBottom: 16, maxWidth: 260 }}
        allowClear
      />

      <Table
        dataSource={displayed}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 15 }}
        size="small"
      />

      <Modal
        open={modal.open}
        title={modal.record ? 'Modifier le module' : 'Nouveau module'}
        onCancel={closeModal}
        onOk={() => form.submit()}
        okText={modal.record ? 'Modifier' : 'Créer'}
        okButtonProps={{ disabled: !sumOk }}
        confirmLoading={createMutation.isPending || updateMutation.isPending}
        width={560}
        destroyOnClose
      >
        {errorMsg && (
          <Alert type="error" message={errorMsg} showIcon style={{ marginBottom: 12 }} />
        )}
        <Form form={form} layout="vertical" onFinish={handleSubmit} style={{ marginTop: 8 }}>
          <Form.Item name="code" label="Code" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Input placeholder="ex: MATH101" maxLength={20} />
          </Form.Item>
          <Form.Item name="name" label="Nom" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Input placeholder="ex: Mathématiques Appliquées" />
          </Form.Item>
          <Form.Item name="departmentId" label="Filière" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Select placeholder="Choisir une filière..." showSearch optionFilterProp="label"
              options={departments.map((d) => ({ value: d.id, label: `${d.code} — ${d.name}` }))} />
          </Form.Item>
          <Form.Item name="semesterId" label="Semestre" rules={[{ required: true, message: 'Obligatoire' }]}>
            <Select placeholder="Choisir un semestre..." showSearch optionFilterProp="label"
              options={semesters.map((s) => ({ value: s.id, label: s.name }))} />
          </Form.Item>
          <Form.Item name="coefModule" label="Coefficient du module" rules={[{ required: true, message: 'Obligatoire' }]}>
            <InputNumber min={0.5} max={10} step={0.5} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="hasTp" label="A des TP ?" valuePropName="checked">
            <Switch />
          </Form.Item>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 12 }}>
            <Form.Item name="coefCc" label="Coef CC" rules={[{ required: true, message: 'Obligatoire' }]}>
              <InputNumber min={0} max={1} step={0.05} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="coefTp" label={
              <Tooltip title={!hasTp ? 'Activez "A des TP" pour ce champ' : ''}>
                Coef TP
              </Tooltip>
            }>
              <InputNumber min={0} max={1} step={0.05} disabled={!hasTp} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="coefEf" label="Coef EF" rules={[{ required: true, message: 'Obligatoire' }]}>
              <InputNumber min={0} max={1} step={0.05} style={{ width: '100%' }} />
            </Form.Item>
          </div>

          <div style={{
            padding: '8px 12px',
            borderRadius: 6,
            background: sumOk ? '#f6ffed' : '#fff2f0',
            border: `1px solid ${sumOk ? '#b7eb8f' : '#ffccc7'}`,
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
          }}>
            <Text style={{ fontSize: 13 }}>
              Somme des coefs ({hasTp ? 'CC + TP + EF' : 'CC + EF'})
            </Text>
            <Text strong style={{ color: sumOk ? '#52c41a' : '#ff4d4f', fontSize: 15 }}>
              {sum.toFixed(2)} {sumOk ? '✓' : '≠ 1.00'}
            </Text>
          </div>
        </Form>
      </Modal>
    </Card>
  )
}
