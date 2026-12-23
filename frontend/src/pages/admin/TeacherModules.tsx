import { Card, Table, Typography, Button, Select, Space, Popconfirm, App, Tag, Divider, Modal } from 'antd'
import { PlusOutlined, DeleteOutlined, ArrowLeftOutlined, EditOutlined } from '@ant-design/icons'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { teacherModuleService } from '@/api/services/teacherModule.service'
import { moduleService } from '@/api/services/module.service'
import { groupService } from '@/api/services/group.service'
import { teacherService } from '@/api/services/teacher.service'
import type { TeacherModuleAssignment } from '@/types/teacher.types'

const { Title, Text } = Typography

export default function TeacherModules() {
  const { teacherId } = useParams<{ teacherId: string }>()
  const id = Number(teacherId)
  const qc = useQueryClient()
  const { message } = App.useApp()
  const navigate = useNavigate()

  const [selectedModuleId, setSelectedModuleId] = useState<number | null>(null)
  const [selectedGroupId, setSelectedGroupId] = useState<number | null>(null)

  const [editTarget, setEditTarget] = useState<TeacherModuleAssignment | null>(null)
  const [editModuleId, setEditModuleId] = useState<number | null>(null)
  const [editGroupId, setEditGroupId] = useState<number | null>(null)

  const { data: teachers = [] } = useQuery({
    queryKey: ['teachers'],
    queryFn: teacherService.getAll,
  })
  const teacher = teachers.find((t) => t.id === id)

  const { data: assignments = [], isLoading } = useQuery({
    queryKey: ['teacher-modules', id],
    queryFn: () => teacherModuleService.getByTeacher(id),
    enabled: !!id,
  })

  const { data: modules = [] } = useQuery({
    queryKey: ['modules'],
    queryFn: moduleService.getAll,
  })

  const { data: groups = [] } = useQuery({
    queryKey: ['groups'],
    queryFn: groupService.getAll,
  })

  const assignMutation = useMutation({
    mutationFn: () => teacherModuleService.assign({ teacherId: id, moduleId: selectedModuleId!, groupId: selectedGroupId! }),
    onSuccess: () => {
      message.success('Affectation ajoutée')
      qc.invalidateQueries({ queryKey: ['teacher-modules', id] })
      setSelectedModuleId(null)
      setSelectedGroupId(null)
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de l\'affectation'
      message.error(msg)
    },
  })

  const updateMutation = useMutation({
    mutationFn: () => teacherModuleService.update({
      teacherId: id,
      oldModuleId: editTarget!.moduleId,
      oldGroupId: editTarget!.groupId,
      newModuleId: editModuleId!,
      newGroupId: editGroupId!,
    }),
    onSuccess: () => {
      message.success('Affectation modifiée')
      qc.invalidateQueries({ queryKey: ['teacher-modules', id] })
      setEditTarget(null)
    },
    onError: (err: any) => {
      const msg = err?.response?.data?.message ?? 'Erreur lors de la modification'
      message.error(msg)
    },
  })

  const unassignMutation = useMutation({
    mutationFn: ({ moduleId, groupId }: { moduleId: number; groupId: number }) =>
      teacherModuleService.unassign(id, moduleId, groupId),
    onSuccess: () => {
      message.success('Affectation supprimée')
      qc.invalidateQueries({ queryKey: ['teacher-modules', id] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const columns = [
    {
      title: 'Module', key: 'module',
      render: (_: unknown, r: TeacherModuleAssignment) => (
        <span><Tag color="geekblue">{r.moduleCode}</Tag> {r.moduleName}</span>
      ),
    },
    {
      title: 'Groupe', dataIndex: 'groupName', key: 'groupName',
      render: (v: string) => <Tag color="blue">{v}</Tag>,
    },
    {
      title: '', key: 'actions', width: 90,
      render: (_: unknown, r: TeacherModuleAssignment) => (
        <Space size="small">
          <Button
            size="small"
            icon={<EditOutlined />}
            onClick={() => { setEditTarget(r); setEditModuleId(r.moduleId); setEditGroupId(r.groupId) }}
          />
          <Popconfirm
            title="Supprimer cette affectation ?"
            onConfirm={() => unassignMutation.mutate({ moduleId: r.moduleId, groupId: r.groupId })}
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
      <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/teachers')} style={{ marginBottom: 16 }}>
        Retour
      </Button>

      <Title level={4} style={{ margin: '0 0 4px' }}>
        Affectations — {teacher ? `${teacher.firstName} ${teacher.lastName}` : `Enseignant #${id}`}
      </Title>
      {teacher?.email && <Text type="secondary">{teacher.email}</Text>}

      <Divider />

      {/* Formulaire d'ajout */}
      <div style={{ display: 'flex', gap: 12, alignItems: 'flex-end', marginBottom: 20, flexWrap: 'wrap' }}>
        <div>
          <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Module</div>
          <Select
            style={{ width: 280 }}
            placeholder="Choisir un module..."
            showSearch
            optionFilterProp="label"
            value={selectedModuleId}
            onChange={setSelectedModuleId}
            options={modules.map((m) => ({ value: m.id, label: `${m.code} — ${m.name}` }))}
          />
        </div>
        <div>
          <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Groupe</div>
          <Select
            style={{ width: 200 }}
            placeholder="Choisir un groupe..."
            showSearch
            optionFilterProp="label"
            value={selectedGroupId}
            onChange={setSelectedGroupId}
            options={groups.map((g) => ({ value: g.id, label: g.name }))}
          />
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          disabled={!selectedModuleId || !selectedGroupId}
          loading={assignMutation.isPending}
          onClick={() => assignMutation.mutate()}
        >
          Affecter
        </Button>
      </div>

      <Table
        dataSource={assignments}
        columns={columns}
        rowKey={(r) => `${r.moduleId}-${r.groupId}`}
        loading={isLoading}
        pagination={false}
        size="small"
        locale={{ emptyText: 'Aucune affectation pour cet enseignant' }}
      />

      <Modal
        open={!!editTarget}
        title="Modifier l'affectation"
        okText="Enregistrer"
        cancelText="Annuler"
        onCancel={() => setEditTarget(null)}
        onOk={() => updateMutation.mutate()}
        confirmLoading={updateMutation.isPending}
        okButtonProps={{ disabled: !editModuleId || !editGroupId }}
      >
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16, marginTop: 16 }}>
          <div>
            <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Module</div>
            <Select
              style={{ width: '100%' }}
              showSearch
              optionFilterProp="label"
              value={editModuleId}
              onChange={setEditModuleId}
              options={modules.map((m) => ({ value: m.id, label: `${m.code} — ${m.name}` }))}
            />
          </div>
          <div>
            <div style={{ fontSize: 13, marginBottom: 4, color: '#555' }}>Groupe</div>
            <Select
              style={{ width: '100%' }}
              showSearch
              optionFilterProp="label"
              value={editGroupId}
              onChange={setEditGroupId}
              options={groups.map((g) => ({ value: g.id, label: g.name }))}
            />
          </div>
        </div>
      </Modal>
    </Card>
  )
}
