import {
  Table, Card, Typography, Button, Tag, Space, Modal, Form,
  Input, App, Alert, Descriptions, Spin, Popconfirm, Upload, List as AntList,
} from 'antd'
import type { UploadFile } from 'antd'
import {
  PlusOutlined, DeleteOutlined, AppstoreOutlined,
  EditOutlined, ExclamationCircleOutlined,
  StopOutlined, CheckCircleOutlined, SearchOutlined,
  FileExcelOutlined, UploadOutlined, DownloadOutlined, InboxOutlined,
} from '@ant-design/icons'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { teacherService } from '@/api/services/teacher.service'
import { exportService } from '@/api/services/export.service'
import type { Teacher, CreateTeacherRequest, UpdateTeacherRequest, TeacherSummary } from '@/types/teacher.types'
import type { StudentImportResult } from '@/types/student.types'
import PhoneField from '@/components/form/PhoneField'
import PageHeader from '@/components/common/PageHeader'
import PasswordStrengthInput, { EMAIL_RULES, PASSWORD_RULES } from '@/components/form/PasswordStrengthInput'

const { Title } = Typography

export default function TeacherList() {
  const qc = useQueryClient()
  const { message } = App.useApp()
  const navigate = useNavigate()

  const [search, setSearch] = useState('')
  const [importOpen, setImportOpen] = useState(false)
  const [importFile, setImportFile] = useState<UploadFile | null>(null)
  const [importResult, setImportResult] = useState<StudentImportResult | null>(null)
  const [importing, setImporting] = useState(false)
  const [createOpen, setCreateOpen] = useState(false)
  const [createForm] = Form.useForm()
  const [createPhone, setCreatePhone] = useState('')

  const [editTarget, setEditTarget] = useState<Teacher | null>(null)
  const [editForm] = Form.useForm()
  const [editPhone, setEditPhone] = useState('')

  const [deleteTarget, setDeleteTarget] = useState<Teacher | null>(null)
  const [summary, setSummary] = useState<TeacherSummary | null>(null)
  const [summaryLoading, setSummaryLoading] = useState(false)

  const { data: teachers = [], isLoading, isError } = useQuery({
    queryKey: ['teachers'],
    queryFn: teacherService.getAll,
  })

  useEffect(() => {
    if (editTarget) {
      editForm.setFieldsValue({
        firstName: editTarget.firstName,
        lastName: editTarget.lastName,
        speciality: editTarget.speciality,
        grade: editTarget.grade,
      })
      setEditPhone(editTarget.phone ?? '')
    }
  }, [editTarget, editForm])

  const createMutation = useMutation({
    mutationFn: (data: CreateTeacherRequest) => teacherService.create(data),
    onSuccess: () => {
      message.success('Enseignant créé avec succès')
      qc.invalidateQueries({ queryKey: ['teachers'] })
      setCreateOpen(false)
      createForm.resetFields()
      setCreatePhone('')
    },
    onError: (err: unknown) => {
      const detail = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Erreur lors de la création'
      message.error(detail)
    },
  })

  const updateMutation = useMutation({
    mutationFn: ({ id, data }: { id: number; data: UpdateTeacherRequest }) =>
      teacherService.update(id, data),
    onSuccess: () => {
      message.success('Enseignant mis à jour')
      qc.invalidateQueries({ queryKey: ['teachers'] })
      setEditTarget(null)
      editForm.resetFields()
      setEditPhone('')
    },
    onError: (err: unknown) => {
      const detail = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Erreur lors de la mise à jour'
      message.error(detail)
    },
  })

  const toggleEnabledMutation = useMutation({
    mutationFn: ({ id, enabled }: { id: number; enabled: boolean }) =>
      teacherService.setEnabled(id, enabled),
    onSuccess: (_, { enabled }) => {
      message.success(enabled ? 'Compte activé' : 'Compte désactivé')
      qc.invalidateQueries({ queryKey: ['teachers'] })
    },
    onError: () => message.error('Erreur'),
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => teacherService.delete(id),
    onSuccess: () => {
      message.success('Enseignant supprimé')
      qc.invalidateQueries({ queryKey: ['teachers'] })
      setDeleteTarget(null)
      setSummary(null)
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const handleDeleteClick = async (record: Teacher) => {
    setDeleteTarget(record)
    setSummary(null)
    setSummaryLoading(true)
    try {
      const data = await teacherService.getSummary(record.id)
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
    !!summary.headOfDepartmentName || summary.moduleCount > 0
  )

  const hasDepartmentData = summary && !!summary.headOfDepartmentName &&
    (summary.departmentGroupCount > 0 || summary.departmentStudentCount > 0)

  const sorted = [...teachers].sort((a, b) => {
    const specA = a.speciality ?? ''
    const specB = b.speciality ?? ''
    if (specA !== specB) return specA.localeCompare(specB)
    const nameA = `${a.lastName} ${a.firstName}`
    const nameB = `${b.lastName} ${b.firstName}`
    return nameA.localeCompare(nameB)
  })

  const filtered = sorted.filter((t) => {
    const q = search.toLowerCase()
    return (
      t.firstName.toLowerCase().includes(q) ||
      t.lastName.toLowerCase().includes(q) ||
      (t.email ?? '').toLowerCase().includes(q) ||
      (t.speciality ?? '').toLowerCase().includes(q)
    )
  })

  const columns = [
    {
      title: 'Nom & Prénom', key: 'name',
      render: (_: unknown, r: Teacher) => `${r.lastName} ${r.firstName}`,
    },
    {
      title: 'Email', dataIndex: 'email', key: 'email',
      render: (v: string) => v ?? '—',
    },
    {
      title: 'Spécialité', dataIndex: 'speciality', key: 'speciality',
      render: (v: string) => v ?? '—',
    },
    {
      title: 'Grade', dataIndex: 'grade', key: 'grade',
      render: (v: string) => v ? <Tag>{v}</Tag> : '—',
    },
    {
      title: 'Téléphone', dataIndex: 'phone', key: 'phone',
      render: (v: string) => v ?? '—',
    },
    {
      title: 'Statut', dataIndex: 'enabled', key: 'enabled', width: 90,
      render: (v: boolean) => v !== false
        ? <Tag color="success">Actif</Tag>
        : <Tag color="error">Désactivé</Tag>,
    },
    {
      title: 'Actions', key: 'actions', width: 180,
      render: (_: unknown, r: Teacher) => (
        <Space>
          <Button
            size="small"
            icon={<AppstoreOutlined />}
            onClick={() => navigate(`/teachers/${r.id}/modules`)}
            title="Gérer les affectations"
          >
            Modules
          </Button>
          <Button
            size="small"
            icon={<EditOutlined />}
            onClick={() => setEditTarget(r)}
          />
          <Popconfirm
            title={r.enabled !== false ? 'Désactiver ce compte ?' : 'Activer ce compte ?'}
            description={r.enabled !== false
              ? "L'enseignant ne pourra plus se connecter."
              : "L'enseignant pourra à nouveau se connecter."}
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

  const handleImport = async () => {
    if (!importFile?.originFileObj) return
    setImporting(true)
    try {
      const result = await teacherService.importExcel(importFile.originFileObj as File)
      setImportResult(result)
      if (result.importedRows > 0) qc.invalidateQueries({ queryKey: ['teachers'] })
    } catch (err: any) {
      message.error(err?.response?.data?.message ?? 'Erreur lors de l\'import')
    } finally {
      setImporting(false)
    }
  }

  return (
    <Card>
      <PageHeader
        title="Enseignants"
        extra={<>
          <Button icon={<FileExcelOutlined />} onClick={async () => { try { await exportService.teachersExcel() } catch { message.error('Erreur lors de l\'export') } }}>Exporter</Button>
          <Button icon={<UploadOutlined />} onClick={() => { setImportOpen(true); setImportResult(null); setImportFile(null) }}>Importer</Button>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreateOpen(true)}>Ajouter</Button>
        </>}
      />

      {isError && (
        <Alert
          type="error"
          message="Impossible de charger les enseignants"
          description="Vérifiez que le serveur backend est démarré."
          showIcon
          style={{ marginBottom: 16 }}
        />
      )}

      <Input
        placeholder="Rechercher par nom, email ou spécialité..."
        prefix={<SearchOutlined />}
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        style={{ marginBottom: 16, maxWidth: 360 }}
        allowClear
      />

      <Table
        dataSource={filtered}
        columns={columns}
        rowKey="id"
        loading={isLoading}
        pagination={{ pageSize: 15 }}
        size="small"
      />

      {/* Import modal */}
      <Modal
        open={importOpen}
        title="Importer des enseignants via Excel"
        onCancel={() => { setImportOpen(false); setImportFile(null); setImportResult(null) }}
        onOk={handleImport}
        okText="Importer"
        confirmLoading={importing}
        okButtonProps={{ disabled: !importFile || !!importResult }}
        width={520}
        destroyOnClose
      >
        <Space direction="vertical" style={{ width: '100%' }}>
          <Button
            icon={<DownloadOutlined />}
            onClick={async () => {
              try {
                const blob = await teacherService.downloadImportTemplate()
                const url = URL.createObjectURL(blob)
                const a = document.createElement('a')
                a.href = url; a.download = 'teacher-import-template.xlsx'; a.click()
                URL.revokeObjectURL(url)
              } catch { message.error('Erreur lors du téléchargement') }
            }}
          >
            Télécharger le template
          </Button>

          <Upload.Dragger
            accept=".xlsx"
            maxCount={1}
            beforeUpload={() => false}
            fileList={importFile ? [importFile] : []}
            onChange={({ fileList }) => setImportFile(fileList[0] ?? null)}
          >
            <p className="ant-upload-drag-icon"><InboxOutlined /></p>
            <p className="ant-upload-text">Glissez ou cliquez pour sélectionner un fichier .xlsx</p>
            <p className="ant-upload-hint">Maximum 150 enseignants par fichier</p>
          </Upload.Dragger>

          {importResult && (
            <Alert
              type={
                importResult.importedRows === 0 ? 'error'
                : importResult.errorRows > 0 ? 'warning'
                : 'success'
              }
              showIcon
              message={
                importResult.importedRows === 0
                  ? `Import échoué — ${importResult.errorRows} erreur(s) sur ${importResult.totalRows} ligne(s)`
                  : `${importResult.importedRows} enseignant(s) importé(s) sur ${importResult.totalRows}${importResult.errorRows > 0 ? ` — ${importResult.errorRows} erreur(s)` : ''}`
              }
              description={
                importResult.errors.length > 0 ? (
                  <AntList
                    size="small"
                    dataSource={importResult.errors}
                    renderItem={(err) => <AntList.Item style={{ color: '#d4380d', fontSize: 12 }}>{err}</AntList.Item>}
                  />
                ) : undefined
              }
            />
          )}
        </Space>
      </Modal>

      {/* Delete confirmation modal */}
      <Modal
        open={!!deleteTarget}
        title={
          <span style={{ color: '#d4380d' }}>
            <ExclamationCircleOutlined style={{ marginRight: 8 }} />
            Supprimer l&rsquo;enseignant &ldquo;{deleteTarget?.lastName} {deleteTarget?.firstName}&rdquo;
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
                message="Cet enseignant est lié à des données qui seront supprimées ou déliées"
                style={{ marginBottom: 16 }}
              />
            )}

            {hasDepartmentData && (
              <Alert
                type="error"
                showIcon
                message={`La filière "${summary!.headOfDepartmentName}" et toutes ses données seront définitivement supprimées`}
                style={{ marginBottom: 12 }}
              />
            )}

            {hasLinkedData && (
              <Descriptions bordered size="small" column={1} style={{ marginBottom: 16 }}>
                {summary.headOfDepartmentName && (
                  <Descriptions.Item label="Filière (sera supprimée)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>
                      {summary.headOfDepartmentName}
                    </span>
                  </Descriptions.Item>
                )}
                {summary.departmentGroupCount > 0 && (
                  <Descriptions.Item label="└─ Groupes">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.departmentGroupCount}</span>
                  </Descriptions.Item>
                )}
                {summary.departmentStudentCount > 0 && (
                  <Descriptions.Item label="└─ Étudiants (et leurs comptes)">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.departmentStudentCount}</span>
                  </Descriptions.Item>
                )}
                {summary.moduleCount > 0 && (
                  <Descriptions.Item label="Modules assignés">
                    <span style={{ color: '#d4380d', fontWeight: 600 }}>{summary.moduleCount}</span>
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

      {/* Edit modal */}
      <Modal
        open={!!editTarget}
        title={`Modifier — ${editTarget?.lastName ?? ''} ${editTarget?.firstName ?? ''}`}
        onCancel={() => { setEditTarget(null); editForm.resetFields(); setEditPhone('') }}
        onOk={() => editForm.submit()}
        okText="Enregistrer"
        confirmLoading={updateMutation.isPending}
        destroyOnClose
      >
        <Form
          form={editForm}
          layout="vertical"
          onFinish={(v: UpdateTeacherRequest) => {
            if (!editPhone) { message.error('Téléphone obligatoire'); return }
            if (!/^\+[1-9]\d{6,14}$/.test(editPhone)) { message.error('Téléphone — Format invalide (ex: +212645230750)'); return }
            editTarget && updateMutation.mutate({ id: editTarget.id, data: { ...v, phone: editPhone } })
          }}
          style={{ marginTop: 8 }}
        >
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="lastName" label="Nom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
            <Form.Item name="firstName" label="Prénom" rules={[{ required: true }]}>
              <Input />
            </Form.Item>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="speciality" label="Spécialité" rules={[{ required: true, message: 'Spécialité obligatoire' }]}>
              <Input placeholder="ex: Informatique" />
            </Form.Item>
            <Form.Item name="grade" label="Grade" rules={[{ required: true, message: 'Grade obligatoire' }]}>
              <Input placeholder="ex: PES, PA, PH..." />
            </Form.Item>
          </div>

          <div style={{ marginBottom: 24 }}>
            <label style={{ display: 'block', marginBottom: 8, fontWeight: 500 }}>
              Téléphone <span style={{ color: '#ff4d4f' }}>*</span>
            </label>
            <PhoneField value={editPhone} onChange={setEditPhone} />
          </div>
        </Form>
      </Modal>

      {/* Create modal */}
      <Modal
        open={createOpen}
        title="Nouvel enseignant"
        onCancel={() => { setCreateOpen(false); createForm.resetFields(); setCreatePhone('') }}
        onOk={() => createForm.submit()}
        okText="Créer"
        confirmLoading={createMutation.isPending}
        width={540}
        destroyOnClose
      >
        <Form
          form={createForm}
          layout="vertical"
          onFinish={(v) => {
            if (!createPhone) { message.error('Téléphone obligatoire'); return }
            if (!/^\+[1-9]\d{6,14}$/.test(createPhone)) { message.error('Téléphone — Format invalide (ex: +212645230750)'); return }
            createMutation.mutate({ ...v, phone: createPhone })
          }}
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

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Form.Item name="speciality" label="Spécialité" rules={[{ required: true, message: 'Spécialité obligatoire' }]}>
              <Input placeholder="ex: Informatique" />
            </Form.Item>
            <Form.Item name="grade" label="Grade" rules={[{ required: true, message: 'Grade obligatoire' }]}>
              <Input placeholder="ex: PES, PA, PH..." />
            </Form.Item>
          </div>

          <div style={{ marginBottom: 24 }}>
            <label style={{ display: 'block', marginBottom: 8, fontWeight: 500 }}>
              Téléphone <span style={{ color: '#ff4d4f' }}>*</span>
            </label>
            <PhoneField value={createPhone} onChange={setCreatePhone} />
          </div>

          <div style={{ borderTop: '1px solid #f0f0f0', paddingTop: 12, marginTop: 4 }}>
            <p style={{ color: '#666', fontSize: 13, marginBottom: 12 }}>Compte d'accès</p>

            <Form.Item name="username" label="Nom d'utilisateur" rules={[{ required: true, min: 3 }]}>
              <Input />
            </Form.Item>

            <Form.Item name="email" label="Email" rules={EMAIL_RULES}>
              <Input placeholder="prenom.nom@edu.uiz.ac.ma" />
            </Form.Item>

            <Form.Item name="password" label="Mot de passe" rules={PASSWORD_RULES}>
              <PasswordStrengthInput placeholder="Mot de passe" />
            </Form.Item>
          </div>
        </Form>
      </Modal>
    </Card>
  )
}
