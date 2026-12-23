import { useQuery } from '@tanstack/react-query'
import { Result, Spin } from 'antd'
import { LockOutlined, ClockCircleOutlined } from '@ant-design/icons'
import { gradePeriodService } from '@/api/services/gradePeriod.service'
import { claimService } from '@/api/services/claim.service'

interface Props {
  children: React.ReactNode
  /**
   * 'grade-period' (default) — admin gate: unlocks once any grade period is locked.
   * 'claim-period' — staff/student gate: unlocks only when admin has opened a claim period.
   */
  mode?: 'grade-period' | 'claim-period'
}

export default function ClaimGate({ children, mode = 'grade-period' }: Props) {
  const { data: hasClosed, isLoading: closedLoading } = useQuery({
    queryKey: ['grade-periods', 'has-closed'],
    queryFn: gradePeriodService.hasClosed,
    staleTime: 30_000,
    enabled: mode === 'grade-period',
  })

  const { data: activePeriods, isLoading: activeLoading } = useQuery({
    queryKey: ['claim-periods', 'active'],
    queryFn: claimService.getActivePeriods,
    staleTime: 30_000,
    enabled: mode === 'claim-period',
  })

  const isLoading = mode === 'grade-period' ? closedLoading : activeLoading

  if (isLoading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', padding: 80 }}>
        <Spin size="large" />
      </div>
    )
  }

  if (mode === 'grade-period' && !hasClosed) {
    return (
      <Result
        icon={<LockOutlined style={{ color: '#8c8c8c' }} />}
        title="Réclamations non disponibles"
        subTitle="La période de saisie des notes n'est pas encore terminée. Les réclamations seront accessibles une fois qu'une période de saisie sera verrouillée."
      />
    )
  }

  if (mode === 'claim-period' && (!activePeriods || activePeriods.length === 0)) {
    return (
      <Result
        icon={<ClockCircleOutlined style={{ color: '#faad14' }} />}
        title="Période de réclamation non ouverte"
        subTitle="L'administrateur n'a pas encore lancé la période de réclamation. Vous serez notifié dès qu'elle sera ouverte."
      />
    )
  }

  return <>{children}</>
}
