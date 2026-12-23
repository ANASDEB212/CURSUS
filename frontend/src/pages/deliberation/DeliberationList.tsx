import { App, Alert, Card, Table, Tag, Typography, Button, Space, Select, Popconfirm } from 'antd'
import { CheckOutlined, DownloadOutlined, PlayCircleOutlined, ClockCircleOutlined, InfoCircleOutlined, DeleteOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { deliberationService } from '@/api/services/deliberation.service'
import { semesterService } from '@/api/services/semester.service'
import { exportService } from '@/api/services/export.service'
import { claimService } from '@/api/services/claim.service'
import type { Deliberation } from '@/types/deliberation.types'
import { DeliberationResult, DeliberationStatus } from '@/types/enums'
import { useMyDepartment } from '@/hooks/useMyDepartment'

const { Title } = Typography

const resultColor: Record<string, string> = {
  VALIDATED: 'green', COMPENSATED: 'orange', FAILED: 'red',
}
const statusColor: Record<string, string> = {
  PENDING: 'default', IN_PROGRESS: 'processing', VALIDATED: 'success', LOCKED: 'warning',
}

export default function DeliberationList() {
  const { modal, message } = App.useApp()
  const qc = useQueryClient()
  const [semesterId, setSemesterId] = useState<number | null>(null)
  const { isHead, myDepartment } = useMyDepartment()
  const myDeptId = myDepartment?.id ?? null

  const { data: semesters = [] } = useQuery({
    queryKey: ['semesters'],
    queryFn: () => semesterService.getAll(),
  })

  const visibleSemesters = isHead && myDepartment
    ? semesters.filter((s) => s.academicYearId === myDepartment.academicYearId)
    : semesters

  const { data: delibs = [], isLoading } = useQuery({
    queryKey: ['deliberations', semesterId],
    queryFn: () => deliberationService.getBySemester(semesterId!),
    enabled: !!semesterId,
  })

  const {
    data: retakeStatus,
    isLoading: retakeLoading,
    isError: retakeError,
  } = useQuery({
    queryKey: ['retake-claim-status', semesterId],
    queryFn: () => claimService.getRetakeClaimStatus(semesterId!),
    enabled: !!semesterId,
    retry: false,
  })

  const firstDelibDone = delibs.length > 0
  // Block when: still loading, API error (safe default), period ACTIVE, or period NONE after first delib
  const deliberationBlocked = !!semesterId && (
    retakeLoading
    || retakeError
    || retakeStatus === 'ACTIVE'
    || (retakeStatus === 'NONE' && firstDelibDone)
  )

  const processMutation = useMutation({
    mutationFn: () => deliberationService.process(semesterId!),
    onSuccess: () => {
      message.success('Délibération lancée')
      qc.invalidateQueries({ queryKey: ['deliberations', semesterId] })
    },
    onError: (err: unknown) => {
      const raw: string = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Erreur lors du lancement de la délibération'
      const items = raw.split(' | ')
      modal.error({
        title: 'Délibération impossible',
        content: (
          <ul style={{ paddingLeft: 20, margin: 0 }}>
            {items.map((item, i) => <li key={i}>{item}</li>)}
          </ul>
        ),
      })
    },
  })

  const validateMutation = useMutation({
    mutationFn: (id: number) => deliberationService.validate(id),
    onSuccess: (_, id) => {
      deliberationService.generatePV(id)
        .then(() => {
          message.success('Délibération validée et PV généré')
        })
        .catch(() => {
          message.warning('Délibération validée mais échec de la génération du PV')
        })
        .finally(() => {
          qc.invalidateQueries({ queryKey: ['deliberations', semesterId] })
        })
    },
    onError: () => message.error('Erreur lors de la validation'),
  })

  const validateAllMutation = useMutation({
    mutationFn: () => deliberationService.validateAll(semesterId!),
    onSuccess: () => {
      message.success('Toutes les délibérations validées et PV générés')
      qc.invalidateQueries({ queryKey: ['deliberations', semesterId] })
    },
    onError: () => message.error('Erreur lors de la validation globale'),
  })

  const deleteOneMutation = useMutation({
    mutationFn: (id: number) => deliberationService.deleteOne(id),
    onSuccess: () => {
      message.success('Délibération supprimée')
      qc.invalidateQueries({ queryKey: ['deliberations', semesterId] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const deleteAllMutation = useMutation({
    mutationFn: () => deliberationService.deleteAllBySemester(semesterId!),
    onSuccess: () => {
      message.success('Toutes les délibérations supprimées')
      qc.invalidateQueries({ queryKey: ['deliberations', semesterId] })
    },
    onError: () => message.error('Erreur lors de la suppression'),
  })

  const columns = [
    { title: 'Étudiant', dataIndex: 'studentName', key: 'studentName' },
    { title: 'CNE', dataIndex: 'studentCne', key: 'studentCne', width: 110 },
    {
      title: 'Moyenne', dataIndex: 'semesterAverage', key: 'semesterAverage', width: 110,
      render: (v: number) =>
        v != null ? <Tag color={v >= 10 ? 'green' : 'red'}>{v} / 20</Tag> : '—',
    },
    {
      title: 'Résultat', dataIndex: 'result', key: 'result', width: 130,
      render: (v: DeliberationResult) => v ? <Tag color={resultColor[v]}>{v}</Tag> : '—',
    },
    {
      title: 'Compensé', key: 'isCompensated', width: 100,
      render: (_: unknown, r: Deliberation) =>
        r.result === DeliberationResult.COMPENSATED
          ? <Tag color="orange">OUI</Tag>
          : <Tag>NON</Tag>,
    },
    {
      title: 'Statut', dataIndex: 'status', key: 'status', width: 120,
      render: (v: DeliberationStatus) => <Tag color={statusColor[v] ?? 'default'}>{v}</Tag>,
    },
    {
      title: 'Actions', key: 'actions', width: 260,
      render: (_: unknown, r: Deliberation) => (
        <Space size="small">
          <Button
            size="small"
            icon={<CheckOutlined />}
            onClick={() => validateMutation.mutate(r.id)}
            disabled={r.status === DeliberationStatus.LOCKED}
          >
            Valider
          </Button>
          <Button
            size="small"
            icon={<DownloadOutlined />}
            disabled={r.status !== DeliberationStatus.LOCKED}
            title={r.status !== DeliberationStatus.LOCKED ? 'PV non encore généré — validez d\'abord la délibération' : 'Télécharger le PV PDF'}
            onClick={() => exportService.deliberationPdf(r.id)}
          />
          {r.status !== 'PENDING' && (
            <Button
              size="small"
              icon={<DownloadOutlined />}
              title="Télécharger le relevé de notes"
              onClick={async () => {
                try {
                  await exportService.transcriptPdfBySemester(r.studentId, semesterId!)
                } catch (e: any) {
                  message.error(e?.message ?? 'Erreur lors du téléchargement du relevé')
                }
              }}
            >
              Relevé
            </Button>
          )}
          <Popconfirm
            title="Supprimer cette délibération ?"
            description="Cette action est irréversible."
            onConfirm={() => deleteOneMutation.mutate(r.id)}
            okText="Supprimer" cancelText="Annuler"
            okButtonProps={{ danger: true }}
          >
            <Button
              size="small"
              danger
              icon={<DeleteOutlined />}
              loading={deleteOneMutation.isPending}
            />
          </Popconfirm>
        </Space>
      ),
    },
  ]

  return (
    <Card>
      <PageHeader
        title="Délibérations"
        extra={<>
          <Select
            placeholder="Choisir un semestre..."
            style={{ width: 260 }}
            onChange={(v) => setSemesterId(Number(v))}
            allowClear
          >
            {visibleSemesters.map((s) => (
              <Select.Option key={s.id} value={s.id}>{s.name}</Select.Option>
            ))}
          </Select>
          {semesterId && (
            <Popconfirm
              title="Lancer la délibération pour ce semestre ?"
              description={isHead && myDepartment ? `Cette action calculera les résultats pour tous les étudiants de la filière ${myDepartment.code} — ${myDepartment.name}.` : "Cette action calculera les résultats pour tous les étudiants."}
              onConfirm={() => processMutation.mutate()}
              okText="Lancer" cancelText="Annuler"
              disabled={deliberationBlocked}
            >
              <Button type="primary" icon={<PlayCircleOutlined />} loading={processMutation.isPending} disabled={deliberationBlocked}>Délibérer</Button>
            </Popconfirm>
          )}
          {semesterId && delibs.some((d) => d.status !== 'LOCKED') && (
            <Popconfirm title="Valider toutes les délibérations ?" description="Cette action validera et générera le PV pour tous les étudiants non encore validés." onConfirm={() => validateAllMutation.mutate()} okText="Tout valider" cancelText="Annuler">
              <Button icon={<CheckOutlined />} loading={validateAllMutation.isPending}>Tout valider</Button>
            </Popconfirm>
          )}
          {semesterId && delibs.length > 0 && (
            <Popconfirm title="Supprimer toutes les délibérations ?" description={`Cette action supprimera définitivement les ${delibs.length} délibérations de ce semestre ainsi que tous les PV associés.`} onConfirm={() => deleteAllMutation.mutate()} okText="Tout supprimer" cancelText="Annuler" okButtonProps={{ danger: true }}>
              <Button danger icon={<DeleteOutlined />} loading={deleteAllMutation.isPending}>Tout supprimer</Button>
            </Popconfirm>
          )}
        </>}
      />

      {semesterId && retakeError && (
        <Alert
          type="error"
          showIcon
          message="Impossible de vérifier le statut de la période de rattrapage"
          description="Vérifiez que le serveur est démarré. La délibération est bloquée par précaution."
          style={{ marginBottom: 16 }}
        />
      )}
      {semesterId && !retakeError && retakeStatus === 'ACTIVE' && (
        <Alert
          type="warning"
          icon={<ClockCircleOutlined />}
          showIcon
          message="Période de réclamation de rattrapage encore ouverte"
          description="La délibération ne peut pas être lancée tant que la période de réclamation est active. Clôturez-la d'abord depuis la gestion des réclamations."
          style={{ marginBottom: 16 }}
        />
      )}
      {semesterId && !retakeError && retakeStatus === 'NONE' && firstDelibDone && (
        <Alert
          type="info"
          icon={<InfoCircleOutlined />}
          showIcon
          message="Période de réclamation de rattrapage non créée"
          description="La première délibération a été effectuée. Créez et clôturez la période de réclamation de rattrapage avant de lancer la délibération de rattrapage."
          style={{ marginBottom: 16 }}
        />
      )}

      {!semesterId ? (
        <div style={{ textAlign: 'center', padding: '40px 0', color: '#aaa' }}>
          Sélectionnez un semestre pour afficher les délibérations.
        </div>
      ) : (
        <Table
          dataSource={delibs as Deliberation[]}
          columns={columns}
          rowKey="id"
          loading={isLoading}
          pagination={{ pageSize: 20 }}
          size="small"
        />
      )}
    </Card>
  )
}
