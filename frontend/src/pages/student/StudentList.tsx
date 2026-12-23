import React, { useEffect, useState } from 'react'
import {
  Table, Button, Space, Tag, Typography, Card, Input, Popconfirm,
  App, Modal, Form, Select, Upload, Alert, List as AntList,
} from 'antd'
import { PlusOutlined, SearchOutlined, FileTextOutlined, DeleteOutlined, EditOutlined, StopOutlined, CheckCircleOutlined, UploadOutlined, DownloadOutlined, InboxOutlined, FileExcelOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import type { UploadFile } from 'antd'
import type { StudentImportResult } from '@/types/student.types'
import PhoneField from '@/components/form/PhoneField'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { studentService } from '@/api/services/student.service'
import { exportService } from '@/api/services/export.service'
import { groupService } from '@/api/services/group.service'
import { academicYearService } from '@/api/services/academicYear.service'
import { useMyDepartment } from '@/hooks/useMyDepartment'
import type { Student, CreateStudentRequest, UpdateStudentRequest } from '@/types/student.types'

const { Title } = Typography

export default function StudentList() {
  const { message } = App.useApp()
  const [search, setSearch] = useState('')
  const [createOpen, setCreateOpen] = useState(false)
  const [editTarget, setEditTarget] = useState<Student | null>(null)
  const [importOpen, setImportOpen] = useState(false)
  const [importGroupId, setImportGroupId] = useState<number | null>(null)
  const [importYearId, setImportYearId] = useState<number | null>(null)
  const [importFile, setImportFile] = useState<UploadFile | null>(null)
  const [importResult, setImportResult] = useState<StudentImportResult | null>(null)
  const [importing, setImporting] = useState(false)
  const navigate = useNavigate()
  const qc = useQueryClient()
  const [createForm] = Form.useForm()
  const [editForm] = Form.useForm()
  const { isHead, myDepartment } = useMyDepartment()
  const myDeptId = myDepartment?.id ?? null

  const { data: students = [], isLoading } = useQuery({
    queryKey: ['students', myDeptId],
    queryFn: () => myDeptId ? studentService.getByDepartment(myDeptId) : studentService.getAll(),
    enabled: !isHead || !!myDeptId,
  })

  const { data: groups = [] } = useQuery({
    queryKey: ['groups', myDeptId],
    queryFn: () => myDeptId ? groupService.getByDepartment(myDeptId) : groupService.getAll(),
    enabled: !isHead || !!myDeptId,
  })

  const { data: academicYears = [] } = useQuery({
    queryKey: ['academic-years'],
    queryFn: academicYearService.getAll,
  })

  useEffect(() => {
    if (editTarget) {
      editForm.setFieldsValue({
        firstName: editTarget.firstName,
        lastName: editTarget.lastName,
        cin: editTarget.cin,
        phone: editTarget.phone,
        email: editTarget.email,
        birthDate: editTarget.birthDate
          ? String(editTarget.birthDate).split('T')[0]
          : undefined,
        groupId: editTarget.groupId,
      })
    }
  }, [editTarget, editForm])

  const createMutation = useMutation({
    mutationFn: (data: CreateStudentRequest) => studentService.create(data),
    onSuccess: () => {
      message.success('Étudiant créé')
      qc.invalidateQueries({ queryKey: ['students'] })
      setCreateOpen(false)
      createForm.resetFields()
    },
    onError: (err: unknown) => {
      const detail = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Erreur lors de la création'
      message.error(detail)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: UpdateStudentRequest }) =>
      studentService.update(id, data),
    onSuccess: () => {
      message.success('Étudiant mis à jour')
      qc.invalidateQueries({ queryKey: ['students'] })
      setEditTarget(null)
      editForm.resetFields()
    },
    onError: (err: unknown) => {
      const detail = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Erreur lors de la mise à jour'
      message.error(detail)
    },
  })

  const toggleEnabledMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      studentService.setEnabled(id, enabled),
    onSuccess: (_, { enabled }) => {
      message.success(enabled ? 'Compte activé' : 'Compte désactivé')
      qc.invalidateQueries({ queryKey: ['students'] })
    },
    onError: () => message.error('Erreur'),
  })

  const deleteMutation = useMutation({
    mutationFn: studentService.delete,
    onSuccess: () => {
      message.success('Étudiant supprimé')
      qc.invalidateQueries({ queryKey: ['students'] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const activeYearLabel = academicYears.find((y) => y.status === 'ACTIVE')?.label

  const filtered = students
    .filter((s) => {
      if (activeYearLabel && s.academicYearLabel !== activeYearLabel) return false
      const q = search.toLowerCase()
      return (
        s.firstName.toLowerCase().includes(q) ||
        s.lastName.toLowerCase().includes(q) ||
        s.cne.toLowerCase().includes(q)
      )
    })
    .sort((a, b) => (a.groupName ?? '').localeCompare(b.groupName ?? ''))

  const columns = [
    { title: 'CNE', dataIndex: 'cne', key: 'cne', width: 120 },
    {
      title: 'Nom & Prénom', key: 'name',
      render: (_: unknown, r: Student) => `${r.lastName} ${r.firstName}`,
    },
    {
      title: 'Groupe', dataIndex: 'groupName', key: 'groupName',
      render: (v: string) => v ? <Tag color="blue">{v}</Tag> : '—',
    },
    { title: 'Filière', dataIndex: 'departmentName', key: 'departmentName' },
    { title: 'Année', dataIndex: 'academicYearLabel', key: 'academicYearLabel' },
    {
      title: 'Statut', dataIndex: 'enabled', key: 'enabled', width: 90,
      render: (v: boolean) => v !== false
        ? <Tag color="success">Actif</Tag>
        : <Tag color="error">Désactivé</Tag>,
    },
    {
      title: 'Actions', key: 'actions', width: 180,
      render: (_: unknown, r: Student) => (
        <Space>
          <Button
            size="small"
            icon={<FileTextOutlined />}
            onClick={() => navigate(`/students/${r.id}/transcript`)}
          >
            Relevé
          </Button>
          {!isHead && (
            <Button
              size="small"
              icon={<EditOutlined />}
              onClick={() => setEditTarget(r)}
            />
          )}
          {!isHead && (
            <Popconfirm
              title={r.enabled !== false ? 'Désactiver ce compte ?' : 'Activer ce compte ?'}
              description={r.enabled !== false
                ? "L'étudiant ne pourra plus se connecter."
                : "L'étudiant pourra à nouveau se connecter."}
              onConfirm={() => toggleEnabledMutation.mutate({ id: r.id, enabled: r.enabled === false })}
              okText="Oui" cancelText="Non"
            >
              <Button
                size="small"
                icon={r.enabled !== false ? <StopOutlined /> : <CheckCircleOutlined />}
                danger={r.enabled !== false}
                style={r.enabled === false ? { color: '#52c41a', borderColor: '#52c41a' } : undefined}
              />
            </Popconfirm>
          )}
          {!isHead && (
            <Popconfirm
              title="Supprimer cet étudiant ?"
              onConfirm={() => deleteMutation.mutate(r.id)}
              okText="Oui" cancelText="Non"
            >
              <Button size="small" danger icon={<DeleteOutlined />} />
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title={`Étudiants${isHead && myDepartment ? ` — ${myDepartment.name}` : ''}`}
        extra={<>
          <Button icon={<FileExcelOutlined />} onClick={async () => { try { await exportService.studentsExcel(myDeptId ? { departmentId: myDeptId } : undefined) } catch { message.error('Erreur lors de l\'export') } }}>Exporter</Button>
          {!isHead && <>
            <Button icon={<UploadOutlined />} onClick={() => { setImportOpen(true); setImportResult(null) }}>Importer</Button>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>Ajouter</Button>
          </>}
        </>}
      />

      <Input
        placeholder="Rechercher par nom ou CNE..."
        prefix={<SearchOutlined />}
        value={search}
        onChange={(e: React.ChangeEvent<HTMLInputElement>) => setSearch(e.target.value)}
        style={{ marginBottom: 16, maxWidth: 320 }}
      />

      <Table
        dataSource={filtered}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 15 }}
        size="small"
      />

      {/* Edit modal */}
      <Modal
        open={!!editTarget}
        title={`Modifier — ${editTarget?.lastName ?? ''} ${editTarget?.firstName ?? ''}`}
        onCancel={() => { setEditTarget(null); editForm.resetFields() }}
        onOk={() => editForm.submit()}
        okText="Enregistrer"
        confirmLoading={updateMutation.isPending}
        width={540}
        destroyOnClose
      >
        <Form
          form={editForm}
          layout="vertical"
          onFinish={(v: UpdateStudentRequest) =>
            editTarget && updateMutation.mutate({ id: editTarget.id, data: v })
          }
          style={{ marginTop: 16 }}
        >
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="lastName" label="Nom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
            <Form.Item name="firstName" label="Prénom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
          </div>

          <Form.Item label="CNE">
            <Input value={editTarget?.cne} disabled />
          </Form.Item>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="cin" label="CIN" rules={[{ required: true, message: 'CIN obligatoire' }]}>
              <Input placeholder="ex: AB123456" />
            </Form.Item>
            <Form.Item name="birthDate" label="Date de naissance" rules={[{ required: true, message: 'Date de naissance obligatoire' }]}>
              <Input type="date" />
            </Form.Item>
          </div>

          <Form.Item name="phone" label="Téléphone" rules={[
            { required: true, message: 'Téléphone obligatoire' },
            { pattern: /^\+[1-9]\d{6,14}$/, message: 'Format invalide — ex: +212645230750' },
          ]}>
            <PhoneField />
          </Form.Item>

          <Form.Item name="email" label="Email" rules={[{ required: true, type: 'email', message: 'Email invalide' }]}>
            <Input placeholder="Adresse email" />
          </Form.Item>

          <Form.Item name="groupId" label="Groupe" rules={[{ required: true, message: 'Groupe obligatoire' }]}>
            <Select
              placeholder="Choisir un groupe"
              showSearch
              optionFilterProp="label"
              options={groups.map((g) => ({ value: g.id, label: g.name }))}
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* Create modal */}
      <Modal
        open={createOpen}
        title="Nouvel étudiant"
        onCancel={() => { setCreateOpen(false); createForm.resetFields() }}
        onOk={() => createForm.submit()}
        okText="Créer"
        confirmLoading={createMutation.isPending}
        width={560}
        destroyOnClose
      >
        <Form form={createForm} layout="vertical" onFinish={(v) => createMutation.mutate(v)} style={{ marginTop: 16 }}>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="lastName" label="Nom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
            <Form.Item name="firstName" label="Prénom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="cne" label="CNE" rules={[{ required: true, message: 'CNE obligatoire' }]}>
              <Input placeholder="ex: D130051234" />
            </Form.Item>
            <Form.Item name="cin" label="CIN" rules={[{ required: true, message: 'CIN obligatoire' }]}>
              <Input placeholder="ex: AB123456" />
            </Form.Item>
          </div>
          <Form.Item name="birthDate" label="Date de naissance" rules={[{ required: true, message: 'Date de naissance obligatoire' }]}>
            <Input type="date" />
          </Form.Item>
          <Form.Item name="phone" label="Téléphone" rules={[
            { required: true, message: 'Téléphone obligatoire' },
            { pattern: /^\+[1-9]\d{6,14}$/, message: 'Format invalide — ex: +212645230750' },
          ]}>
            <PhoneField />
          </Form.Item>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="groupId" label="Groupe" rules={[{ required: true, message: 'Groupe obligatoire' }]}>
              <Select placeholder="Groupe..."
                options={groups.map((g) => ({ value: g.id, label: g.name }))} />
            </Form.Item>
            <Form.Item name="academicYearId" label="Année académique" rules={[{ required: true, message: 'Année académique obligatoire' }]}>
              <Select placeholder="Année..."
                options={academicYears.map((y) => ({ value: y.id, label: y.label }))} />
            </Form.Item>
          </div>
          <div style={{ borderTop: '1px solid #f0f0f0', paddingTop: 12, marginTop: 4 }}>
            <p style={{ color: '#666', fontSize: 13, marginBottom: 12 }}>Compte d'accès</p>
            <Form.Item name="username" label="Nom d'utilisateur" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
            <Form.Item name="email" label="Email" rules={[{ required: true, type: 'email' }]}>
              <Input />
            </Form.Item>
            <Form.Item name="password" label="Mot de passe" rules={[{ required: true, min: 6 }]}>
              <Input.Password />
            </Form.Item>
          </div>
        </Form>
      </Modal>

      {/* Import modal */}
      <Modal
        open={importOpen}
        title="Importer des étudiants (Excel)"
        onCancel={() => { setImportOpen(false); setImportFile(null); setImportResult(null) }}
        footer={null}
        width={560}
        destroyOnClose
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16, marginTop: 16 }}>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <div>
              <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Groupe *</div>
              <Select
                style={{ width: '100%' }}
                placeholder="Choisir un groupe"
                showSearch optionFilterProp="label"
                value={importGroupId}
                onChange={setImportGroupId}
                options={groups.map((g) => ({ value: g.id, label: g.name }))}
              />
            </div>
            <div>
              <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Année académique *</div>
              <Select
                style={{ width: '100%' }}
                placeholder="Choisir une année"
                showSearch optionFilterProp="label"
                value={importYearId}
                onChange={setImportYearId}
                options={academicYears.map((y) => ({ value: y.id, label: y.label }))}
              />
            </div>
          </div>

          <Button
            icon={<DownloadOutlined />}
            onClick={async () => {
              const blob = await studentService.downloadImportTemplate()
              const url = URL.createObjectURL(blob)
              const a = document.createElement('a')
              a.href = url; a.download = 'student-import-template.xlsx'; a.click()
              URL.revokeObjectURL(url)
            }}
          >
            Télécharger le template Excel
          </Button>

          <Upload.Dragger
            accept=".xlsx"
            maxCount={1}
            beforeUpload={(file) => { setImportFile({ uid: '-1', name: file.name, originFileObj: file } as UploadFile); return false }}
            onRemove={() => setImportFile(null)}
            fileList={importFile ? [importFile] : []}
          >
            <p className="ant-upload-drag-icon"><InboxOutlined /></p>
            <p className="ant-upload-text">Glissez le fichier ici ou cliquez pour sélectionner</p>
            <p className="ant-upload-hint">.xlsx uniquement — max 150 étudiants</p>
          </Upload.Dragger>

          <Button
            type="primary"
            loading={importing}
            disabled={!importFile || !importGroupId || !importYearId}
            onClick={async () => {
              if (!importFile?.originFileObj || !importGroupId || !importYearId) return
              setImporting(true)
              try {
                const result = await studentService.importExcel(importFile.originFileObj as File, importGroupId, importYearId)
                setImportResult(result)
                qc.invalidateQueries({ queryKey: ['students'] })
              } catch (err: any) {
                message.error(err?.response?.data?.message ?? 'Erreur lors de l\'import')
              } finally {
                setImporting(false)
              }
            }}
          >
            Importer
          </Button>

          {importResult && (
            <div>
              <Alert
                type={
                  importResult.importedRows === 0 ? 'error'
                  : importResult.errorRows > 0 ? 'warning'
                  : 'success'
                }
                message={
                  importResult.importedRows === 0
                    ? `Import échoué — ${importResult.errorRows} erreur(s) sur ${importResult.totalRows} ligne(s)`
                    : `${importResult.importedRows} étudiant(s) importé(s) sur ${importResult.totalRows}${importResult.errorRows > 0 ? ` — ${importResult.errorRows} erreur(s)` : ''}`
                }
                showIcon
                style={{ marginBottom: 8 }}
              />
              {importResult.errors.length > 0 && (
                <AntList
                  size="small"
                  bordered
                  dataSource={importResult.errors}
                  renderItem={(err) => <AntList.Item style={{ color: '#d4380d', fontSize: 12 }}>{err}</AntList.Item>}
                  style={{ maxHeight: 200, overflowY: 'auto' }}
                />
              )}
            </div>
          )}
        </div>
      </Modal>
    </Card>
  )
}
