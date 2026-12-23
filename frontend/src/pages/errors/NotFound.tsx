import { Button, Result } from 'antd'
import { useNavigate } from 'react-router-dom'

export default function NotFound() {
  const navigate = useNavigate()
  return (
    <Result
      status="404"
      title="404"
      subTitle="Page introuvable."
      extra={<Button type="primary" onClick={() => navigate('/dashboard')}>Retour</Button>}
    />
  )
}
