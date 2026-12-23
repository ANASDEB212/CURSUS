import { Form, Input, Button, Card, Typography, Alert, Divider, Modal, Steps, message } from 'antd'
import { UserOutlined, LockOutlined, MailOutlined, KeyOutlined } from '@ant-design/icons'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { authService } from '@/api/services/auth.service'
import { useAuth } from '@/contexts/AuthContext'
import { Role } from '@/types/enums'
import PasswordStrengthInput, { PASSWORD_RULES } from '@/components/form/PasswordStrengthInput'

const { Title, Text } = Typography

const styles = `
  @keyframes gradientShift {
    0%   { background-position: 0% 50%; }
    50%  { background-position: 100% 50%; }
    100% { background-position: 0% 50%; }
  }

  @keyframes fadeInUp {
    from { opacity: 0; transform: translateY(32px); }
    to   { opacity: 1; transform: translateY(0); }
  }

  @keyframes floatCard {
    0%, 100% { transform: translateY(0px); }
    50%       { transform: translateY(-6px); }
  }

  @keyframes dotsMove {
    from { transform: translateY(0); }
    to   { transform: translateY(-40px); }
  }

  .login-card {
    animation: fadeInUp 0.6s cubic-bezier(0.22, 1, 0.36, 1) both,
               floatCard 6s ease-in-out 0.6s infinite;
  }

  .login-btn {
    position: relative;
    overflow: hidden;
    transition: opacity 0.2s, box-shadow 0.2s !important;
  }
  .login-btn:hover {
    opacity: 0.92;
    box-shadow: 0 6px 20px rgba(0, 58, 140, 0.5) !important;
  }
  .login-btn::after {
    content: '';
    position: absolute;
    top: 0; left: -100%;
    width: 60%; height: 100%;
    background: linear-gradient(90deg, transparent, rgba(255,255,255,0.18), transparent);
    animation: shimmer 2.4s ease-in-out 1.2s infinite;
  }
  @keyframes shimmer {
    0%   { left: -100%; }
    60%  { left: 150%; }
    100% { left: 150%; }
  }

  .login-input .ant-input,
  .login-input .ant-input-password {
    transition: border-color 0.25s, box-shadow 0.25s;
  }
  .login-input .ant-input:focus,
  .login-input .ant-input-affix-wrapper-focused {
    box-shadow: 0 0 0 3px rgba(0, 58, 140, 0.12) !important;
  }

  .dots-bg {
    animation: dotsMove 12s linear infinite;
  }
`

export default function Login() {
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const { login } = useAuth()
  const navigate = useNavigate()

  // --- Forgot password state ---
  const [resetOpen, setResetOpen] = useState(false)
  const [resetStep, setResetStep] = useState(0)
  const [resetLoading, setResetLoading] = useState(false)
  const [emailForm] = Form.useForm()
  const [confirmForm] = Form.useForm()

  const openReset = () => {
    setResetStep(0)
    emailForm.resetFields()
    confirmForm.resetFields()
    setResetOpen(true)
  }

  const handleEmailSubmit = async (values: { email: string }) => {
    setResetLoading(true)
    try {
      await authService.resetPasswordRequest(values.email)
      message.success('Si cet email existe, un token a été généré. Vérifiez les logs du serveur.')
      setResetStep(1)
    } catch (e: any) {
      message.error(e?.response?.data?.message ?? 'Erreur lors de la demande de réinitialisation')
    } finally {
      setResetLoading(false)
    }
  }

  const handleConfirmSubmit = async (values: { token: string; newPassword: string; confirm: string }) => {
    setResetLoading(true)
    try {
      await authService.resetPasswordConfirm(values.token.trim(), values.newPassword)
      message.success('Mot de passe réinitialisé avec succès !')
      setResetOpen(false)
    } catch (e: any) {
      message.error(e?.response?.data?.message ?? 'Token invalide ou expiré')
    } finally {
      setResetLoading(false)
    }
  }
  // --- End forgot password ---

  const onFinish = async (values: { username: string; password: string }) => {
    setLoading(true)
    setError('')
    try {
      const data = await authService.login(values)
      login(data)
      const routes: Record<Role, string> = {
        [Role.ROLE_ADMIN]: '/dashboard',
        [Role.ROLE_HEAD_OF_DEPARTMENT]: '/dashboard',
        [Role.ROLE_TEACHER]: '/dashboard',
        [Role.ROLE_STUDENT]: '/dashboard',
      }
      navigate(routes[data.role] ?? '/dashboard')
    } catch {
      setError('Identifiants incorrects. Veuillez réessayer.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <>
      <style>{styles}</style>
      <div style={{
        minHeight: '100vh',
        background: 'linear-gradient(135deg, #001529 0%, #002d6e 40%, #003a8c 100%)',
        backgroundSize: '200% 200%',
        animation: 'gradientShift 10s ease infinite',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        position: 'relative',
        overflow: 'hidden',
      }}>
        {/* Animated dot pattern */}
        <svg
          className="dots-bg"
          style={{ position: 'absolute', inset: 0, width: '100%', height: '140%', opacity: 0.05, pointerEvents: 'none' }}
        >
          <defs>
            <pattern id="dots" width="40" height="40" patternUnits="userSpaceOnUse">
              <circle cx="20" cy="20" r="1.2" fill="white" />
            </pattern>
          </defs>
          <rect width="100%" height="100%" fill="url(#dots)" />
        </svg>

        {/* Decorative blurred circles */}
        <div style={{
          position: 'absolute', width: 320, height: 320,
          borderRadius: '50%', background: 'rgba(0,58,140,0.35)',
          filter: 'blur(80px)', top: '-80px', right: '-60px', pointerEvents: 'none',
        }} />
        <div style={{
          position: 'absolute', width: 240, height: 240,
          borderRadius: '50%', background: 'rgba(0,21,41,0.5)',
          filter: 'blur(60px)', bottom: '-60px', left: '-40px', pointerEvents: 'none',
        }} />

        <Card
          className="login-card"
          style={{
            width: 420,
            borderRadius: 14,
            boxShadow: '0 20px 60px rgba(0,0,0,0.45)',
            border: 'none',
          }}
        >
          <div style={{ textAlign: 'center', marginBottom: 32 }}>
            <img
              src="/cursus_logo.png"
              alt="CURSUS"
              style={{ width: 180, maxWidth: '100%', height: 'auto', marginBottom: 16, objectFit: 'contain' }}
            />
            <Title level={3} style={{ margin: 0, color: '#001529' }}>
              Plateforme académique
            </Title>
            <Text type="secondary" style={{ fontSize: 13 }}>Gestion des notes et des résultats</Text>
          </div>

          <Divider style={{ margin: '0 0 24px' }} />

          {error && (
            <Alert message={error} type="error" showIcon style={{ marginBottom: 20, borderRadius: 8 }} />
          )}

          <Form onFinish={onFinish} layout="vertical" size="large">
            <Form.Item
              name="username"
              className="login-input"
              rules={[{ required: true, message: "Nom d'utilisateur requis" }]}
            >
              <Input
                prefix={<UserOutlined style={{ color: '#003a8c' }} />}
                placeholder="Nom d'utilisateur"
                style={{ borderRadius: 8 }}
              />
            </Form.Item>

            <Form.Item
              name="password"
              className="login-input"
              rules={[{ required: true, message: 'Mot de passe requis' }]}
            >
              <Input.Password
                prefix={<LockOutlined style={{ color: '#003a8c' }} />}
                placeholder="Mot de passe"
                style={{ borderRadius: 8 }}
              />
            </Form.Item>

            <Form.Item style={{ marginBottom: 8 }}>
              <Button
                type="primary"
                htmlType="submit"
                block
                loading={loading}
                className="login-btn"
                style={{
                  height: 46,
                  borderRadius: 8,
                  fontSize: 15,
                  fontWeight: 600,
                  background: 'linear-gradient(90deg, #001529 0%, #003a8c 100%)',
                  border: 'none',
                }}
              >
                Se connecter
              </Button>
            </Form.Item>
          </Form>

          <div style={{ textAlign: 'center', marginTop: 4, marginBottom: 8 }}>
            <Button
              type="link"
              size="small"
              style={{ color: '#003a8c', fontSize: 13, padding: 0 }}
              onClick={openReset}
            >
              Mot de passe oublié ?
            </Button>
          </div>

          <div style={{ textAlign: 'center', marginTop: 16, marginBottom: 8 }}>
            <Text type="secondary" style={{ fontSize: 12 }}>
              Besoin d’aide ? Contactez votre administrateur.
            </Text>
          </div>

          <div style={{ textAlign: 'center', marginTop: 8 }}>
            <Text type="secondary" style={{ fontSize: 11 }}>
              © {new Date().getFullYear()} CURSUS
            </Text>
          </div>
        </Card>
      </div>

      {/* ── Forgot password modal ── */}
      <Modal
        open={resetOpen}
        onCancel={() => setResetOpen(false)}
        footer={null}
        title={null}
        width={440}
        styles={{ body: { padding: '32px 32px 16px' } }}
        destroyOnClose
      >
        {/* Header */}
        <div style={{ textAlign: 'center', marginBottom: 24 }}>
          <div style={{
            width: 52, height: 52, borderRadius: '50%',
            background: 'linear-gradient(135deg, #001529, #003a8c)',
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            margin: '0 auto 12px',
          }}>
            <LockOutlined style={{ fontSize: 22, color: '#fff' }} />
          </div>
          <Typography.Title level={4} style={{ margin: 0 }}>
            Réinitialiser le mot de passe
          </Typography.Title>
          <Typography.Text type="secondary" style={{ fontSize: 13 }}>
            {resetStep === 0
              ? 'Entrez votre adresse email associée au compte'
              : 'Collez le token reçu et choisissez un nouveau mot de passe'}
          </Typography.Text>
        </div>

        <Steps
          current={resetStep}
          size="small"
          style={{ marginBottom: 28 }}
          items={[
            { title: 'Email' },
            { title: 'Nouveau mot de passe' },
          ]}
        />

        {/* Step 1 — email */}
        {resetStep === 0 && (
          <Form form={emailForm} onFinish={handleEmailSubmit} layout="vertical" size="large">
            <Form.Item
              name="email"
              label="Adresse email"
              rules={[
                { required: true, message: 'Champ requis' },
                { type: 'email', message: 'Email invalide' },
              ]}
            >
              <Input
                prefix={<MailOutlined style={{ color: '#003a8c' }} />}
                placeholder="votre.email@..."
                style={{ borderRadius: 8 }}
              />
            </Form.Item>
            <Form.Item style={{ marginBottom: 0 }}>
              <Button
                type="primary"
                htmlType="submit"
                block
                loading={resetLoading}
                style={{
                  height: 42,
                  borderRadius: 8,
                  background: 'linear-gradient(90deg, #001529, #003a8c)',
                  border: 'none',
                  fontWeight: 600,
                }}
              >
                Envoyer
              </Button>
            </Form.Item>
          </Form>
        )}

        {/* Step 2 — token + new password */}
        {resetStep === 1 && (
          <Form form={confirmForm} onFinish={handleConfirmSubmit} layout="vertical" size="large">
            <Form.Item
              name="token"
              label="Token de réinitialisation"
              rules={[{ required: true, message: 'Champ requis' }]}
            >
              <Input
                prefix={<KeyOutlined style={{ color: '#003a8c' }} />}
                placeholder="Collez le token ici"
                style={{ borderRadius: 8, fontFamily: 'monospace' }}
              />
            </Form.Item>
            <Form.Item
              name="newPassword"
              label="Nouveau mot de passe"
              rules={PASSWORD_RULES}
            >
              <PasswordStrengthInput placeholder="Nouveau mot de passe" />
            </Form.Item>
            <Form.Item
              name="confirm"
              label="Confirmer le mot de passe"
              dependencies={['newPassword']}
              rules={[
                { required: true, message: 'Champ requis' },
                ({ getFieldValue }) => ({
                  validator(_, value) {
                    if (!value || getFieldValue('newPassword') === value) return Promise.resolve()
                    return Promise.reject(new Error('Les mots de passe ne correspondent pas'))
                  },
                }),
              ]}
            >
              <Input.Password
                prefix={<LockOutlined style={{ color: '#003a8c' }} />}
                placeholder="Confirmez le mot de passe"
                style={{ borderRadius: 8 }}
              />
            </Form.Item>
            <div style={{ display: 'flex', gap: 8 }}>
              <Button
                style={{ flex: 1, height: 42, borderRadius: 8 }}
                onClick={() => setResetStep(0)}
              >
                Retour
              </Button>
              <Button
                type="primary"
                htmlType="submit"
                loading={resetLoading}
                style={{
                  flex: 2,
                  height: 42,
                  borderRadius: 8,
                  background: 'linear-gradient(90deg, #001529, #003a8c)',
                  border: 'none',
                  fontWeight: 600,
                }}
              >
                Réinitialiser
              </Button>
            </div>
          </Form>
        )}
      </Modal>
    </>
  )
}
