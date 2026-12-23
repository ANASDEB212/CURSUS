import { Card, Table, Typography, Button, Space, Select, InputNumber, Tag, Tooltip, Alert } from 'antd'
import { SearchOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { auditService } from '@/api/services/audit.service'
import type { AuditLog } from '@/types/audit.types'

const { Title, Text } = Typography

type SearchMode = 'user' | 'grade' | 'entity'

const ENTITY_TYPES = ['GRADE', 'STUDENT', 'MODULE', 'DELIBERATION', 'CLAIM', 'DEPARTMENT', 'SEMESTER']

const actionColor: Record<string, string> = {
  CREATE: 'green',
  UPDATE: 'blue',
  DELETE: 'red',
  VALIDATE: 'purple',
  IMPORT: 'cyan',
  LOCK: 'orange',
}

export default function AuditLogPage() {
  const [mode, setMode] = useState<SearchMode>('user')
  const [userId, setUserId] = useState<number | null>(null)
  const [gradeId, setGradeId] = useState<number | null>(null)
  const [entityType, setEntityType] = useState<string>('')
  const [entityId, setEntityId] = useState<number | null>(null)
  const [searchKey, setSearchKey] = useState<string | null>(null)

  const isReady =
    (mode === 'user' && !!userId) ||
    (mode === 'grade' && !!gradeId) ||
    (mode === 'entity' && !!entityType && !!entityId)

  const queryFn = () => {
    if (mode === 'user') return auditService.getByUser(userId!)
    if (mode === 'grade') return auditService.getByGrade(gradeId!)
    return auditService.getByEntity(entityType, entityId!)
  }

  const { data: logs = [], isLoading, error } = useQuery({
    queryKey: ['audit', searchKey],
    queryFn,
    enabled: !!searchKey,
    retry: false,
  })

  const is404 = (error as any)?.response?.status === 404
  const activeId = mode === 'user' ? userId : mode === 'grade' ? gradeId : entityId
  const tableLabel =
    mode === 'user' ? 'utilisateurs' :
    mode === 'grade' ? 'notes (grades)' :
    entityType || 'entités'

  const handleSearch = () => {
    if (!isReady) return
    const key =
      mode === 'user' ? `user-${userId}` :
      mode === 'grade' ? `grade-${gradeId}` :
      `entity-${entityType}-${entityId}`
    setSearchKey(key)
  }

  const columns = [
    {
      title: 'Action', dataIndex: 'action', key: 'action', width: 110,
      render: (v: string) => {
        const base = v?.split('_')[0] ?? v
        return <Tag color={actionColor[base] ?? 'default'}>{v}</Tag>
      },
    },
    { title: 'Entité', dataIndex: 'entityType', key: 'entityType', width: 120,
      render: (v: string) => <Tag>{v}</Tag> },
    { title: 'ID entité', dataIndex: 'entityId', key: 'entityId', width: 80 },
    { title: 'Effectué par', dataIndex: 'performedByUsername', key: 'performedByUsername', width: 150 },
    {
      title: 'Date', dataIndex: 'performedAt', key: 'performedAt', width: 160,
      render: (v: string) => v ? new Date(v).toLocaleString('fr-FR') : '—',
    },
    {
      title: 'Ancienne valeur', dataIndex: 'oldValue', key: 'oldValue',
      render: (v: string) => v
        ? <Tooltip title={v}><Text type="secondary" style={{ fontSize: 12 }}>{v.slice(0, 40)}{v.length > 40 ? '…' : ''}</Text></Tooltip>
        : '—',
    },
    {
      title: 'Nouvelle valeur', dataIndex: 'newValue', key: 'newValue',
      render: (v: string) => v
        ? <Tooltip title={v}><Text style={{ fontSize: 12 }}>{v.slice(0, 40)}{v.length > 40 ? '…' : ''}</Text></Tooltip>
        : '—',
    },
  ]

  return (
    <Card>
      <PageHeader title="Journal d'audit" />

      <Card size="small" style={{ marginBottom: 20, background: '#fafafa' }}>
        <Space size={12} wrap>
          <Select
            value={mode}
            onChange={(v) => { setMode(v); setSearchKey(null) }}
            style={{ width: 180 }}
          >
            <Select.Option value="user">Par utilisateur</Select.Option>
            <Select.Option value="grade">Par note</Select.Option>
            <Select.Option value="entity">Par entité</Select.Option>
          </Select>

          {mode === 'user' && (
            <InputNumber
              placeholder="ID utilisateur"
              min={1}
              value={userId}
              onChange={(v) => setUserId(v)}
              style={{ width: 160 }}
            />
          )}

          {mode === 'grade' && (
            <InputNumber
              placeholder="ID de la note"
              min={1}
              value={gradeId}
              onChange={(v) => setGradeId(v)}
              style={{ width: 160 }}
            />
          )}

          {mode === 'entity' && (
            <>
              <Select
                placeholder="Type d'entité"
                value={entityType || undefined}
                onChange={(v) => setEntityType(v)}
                style={{ width: 160 }}
              >
                {ENTITY_TYPES.map((t) => (
                  <Select.Option key={t} value={t}>{t}</Select.Option>
                ))}
              </Select>
              <InputNumber
                placeholder="ID de l'entité"
                min={1}
                value={entityId}
                onChange={(v) => setEntityId(v)}
                style={{ width: 150 }}
              />
            </>
          )}

          <Button
            type="primary"
            icon={<SearchOutlined />}
            onClick={handleSearch}
            disabled={!isReady}
          >
            Rechercher
          </Button>
        </Space>
      </Card>

      {searchKey && is404 && (
        <Alert
          type="warning"
          showIcon
          message={`L'ID ${activeId} n'existe pas dans la table ${tableLabel}`}
          style={{ marginBottom: 16 }}
        />
      )}

      {searchKey && !is404 && (
        <Table
          dataSource={logs as AuditLog[]}
          columns={columns}
          rowKey="id"
          loading={isLoading}
          pagination={{ pageSize: 20 }}
          size="small"
          locale={{ emptyText: 'Aucun log trouvé pour cet ID' }}
        />
      )}

      {!searchKey && (
        <div style={{ textAlign: 'center', padding: '40px 0', color: '#aaa' }}>
          Sélectionnez un critère de recherche et cliquez sur Rechercher.
        </div>
      )}
    </Card>
  )
}
