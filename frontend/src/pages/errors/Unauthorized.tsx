import { Button, Result } from 'antd'
import { useNavigate } from 'react-router-dom'

export default function Unauthorized() {
  const navigate = useNavigate()
  return (
    <Result
      status="403"
      title="403"
      subTitle="Vous n'avez pas les droits nécessaires pour accéder à cette page."
      extra={<Button type="primary" onClick={() => navigate('/dashboard')}>Retour</Button>}
    />
  )
}
