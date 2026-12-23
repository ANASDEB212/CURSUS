import {
  Card, Form, Input, Button, Typography, Divider,
  Descriptions, Spin, Tag, App,
} from 'antd'
import { CheckCircleOutlined } from '@ant-design/icons'
import PageHeader from '@/components/common/PageHeader'
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect } from 'react'
import PhoneField from '@/components/form/PhoneField'
import PasswordStrengthInput, { PASSWORD_RULES } from '@/components/form/PasswordStrengthInput'
import api from '@/api/axios.config'
import { authService } from '@/api/services/auth.service'

const { Title } = Typography

const ROLE_LABELS: Record<string, string> = {
  ROLE_ADMIN: 'Administrateur',
  ROLE_HEAD_OF_DEPARTMENT: 'Chef de filière',
  ROLE_TEACHER: 'Enseignant',
  ROLE_STUDENT: 'Étudiant',
}

const ROLE_COLORS: Record<string, string> = {
  ROLE_ADMIN: 'red',
  ROLE_HEAD_OF_DEPARTMENT: 'purple',
  ROLE_TEACHER: 'blue',
  ROLE_STUDENT: 'green',
}

export default function MyProfile() {
  const qc = useQueryClient()
  const { message, notification } = App.useApp()
  const [profileForm] = Form.useForm()
  const [pwdForm] = Form.useForm()

  const { data: profile, isLoading } = useQuery({
    queryKey: ['my-profile'],
    queryFn: () => api.get('/profile/me').then((r) => r.data),
    staleTime: 0,
  })

  const role = profile?.role as string | undefined
  const isStudent = role === 'ROLE_STUDENT'
  const isTeacherOrHead = role === 'ROLE_TEACHER' || role === 'ROLE_HEAD_OF_DEPARTMENT'
  const isHead = role === 'ROLE_HEAD_OF_DEPARTMENT'

  useEffect(() => {
    if (profile) {
      profileForm.setFieldsValue({
        username:  profile.username  ?? '',
        firstName: profile.firstName ?? '',
        lastName:  profile.lastName  ?? '',
        email:     profile.email     ?? '',
        phone:     profile.phone     ?? '',
      })
    }
  }, [profile, profileForm])

  const updateMutation = useMutation({
    mutationFn: (data: object) => api.put('/profile/me', data).then((r) => r.data),
    onSuccess: (saved) => {
      qc.invalidateQueries({ queryKey: ['my-profile'] })
      const name = saved?.role === 'ROLE_ADMIN'
        ? saved?.username
        : `${saved?.firstName ?? ''} ${saved?.lastName ?? ''}`.trim()
      notification.success({
        message: '✅ Enregistré avec succès',
        description: `Les informations de « ${name} » ont été sauvegardées dans la base de données.`,
        icon: <CheckCircleOutlined style={{ color: '#52c41a' }} />,
        duration: 5,
        placement: 'topRight',
      })
    },
    onError: (err: unknown) => {
      const detail = (err as { response?: { data?: { message?: string } } })
        ?.response?.data?.message ?? 'Vérifiez les champs et réessayez.'
      message.error(`Erreur : ${detail}`)
    },
  })

  const pwdMutation = useMutation({
    mutationFn: (data: { currentPassword: string; newPassword: string }) =>
      authService.changePassword(data),
    onSuccess: () => {
      message.success('Mot de passe modifié avec succès')
      pwdForm.resetFields()
    },
    onError: () => message.error('Mot de passe actuel incorrect'),
  })

  if (isLoading) {
    return <Spin style={{ display: 'block', marginTop: 80, textAlign: 'center' }} />
  }

  return (
    <div style={{ maxWidth: 620 }}>
      <Card>
        <PageHeader title="Mon Profil" />

        {/* ── Read-only info ── */}
        <Descriptions column={1} size="small" style={{ marginBottom: 24 }}>
          <Descriptions.Item label="Nom d'utilisateur">
            <strong>{profile?.username}</strong>
          </Descriptions.Item>
          <Descriptions.Item label="Rôle">
            <Tag color={ROLE_COLORS[role ?? ''] ?? 'default'}>
              {ROLE_LABELS[role ?? ''] ?? role}
            </Tag>
          </Descriptions.Item>

          {/* Teacher / Head fields */}
          {isTeacherOrHead && profile?.speciality && (
            <Descriptions.Item label="Spécialité">{profile.speciality}</Descriptions.Item>
          )}
          {isTeacherOrHead && profile?.grade && (
            <Descriptions.Item label="Grade">{profile.grade}</Descriptions.Item>
          )}
          {isHead && profile?.departmentName && (
            <Descriptions.Item label="Filière gérée">{profile.departmentName}</Descriptions.Item>
          )}

          {/* Student fields */}
          {isStudent && profile?.departmentName && (
            <Descriptions.Item label="Filière">{profile.departmentName}</Descriptions.Item>
          )}
          {isStudent && profile?.groupName && (
            <Descriptions.Item label="Groupe">{profile.groupName}</Descriptions.Item>
          )}
          {isStudent && profile?.academicYearLabel && (
            <Descriptions.Item label="Année académique">{profile.academicYearLabel}</Descriptions.Item>
          )}
          {isStudent && profile?.cne && (
            <Descriptions.Item label="CNE">{profile.cne}</Descriptions.Item>
          )}
          {isStudent && profile?.birthDate && (
            <Descriptions.Item label="Date de naissance">
              {new Date(profile.birthDate).toLocaleDateString('fr-FR')}
            </Descriptions.Item>
          )}
        </Descriptions>

        <Divider />

        {/* ── Editable form ── */}
        <Title level={5} style={{ marginBottom: 16 }}>Informations modifiables</Title>
        <Form form={profileForm} layout="vertical" onFinish={(v) => updateMutation.mutate(v)}>
          {role === 'ROLE_ADMIN' ? (
            <Form.Item name="username" label="Nom d'utilisateur" rules={[{ required: true, min: 3 }]}>
              <Input placeholder="Nom d'utilisateur" />
            </Form.Item>
          ) : (
            <>
              <Form.Item name="firstName" label="Prénom">
                <Input placeholder="Votre prénom" />
              </Form.Item>
              <Form.Item name="lastName" label="Nom">
                <Input placeholder="Votre nom" />
              </Form.Item>
            </>
          )}

          <Form.Item name="email" label="Email">
            <Input disabled style={{ color: 'rgba(0,0,0,0.45)', cursor: 'not-allowed' }} />
          </Form.Item>

          <Form.Item name="phone" label="Téléphone">
            <PhoneField />
          </Form.Item>

          <Button
            type="primary"
            htmlType="submit"
            loading={updateMutation.isPending}
            style={{ minWidth: 140 }}
          >
            {updateMutation.isPending ? 'Enregistrement...' : 'Enregistrer'}
          </Button>
        </Form>

        <Divider />

        {/* ── Password change ── */}
        <Title level={5} style={{ marginBottom: 16 }}>Changer le mot de passe</Title>
        <Form form={pwdForm} layout="vertical" onFinish={(v) => pwdMutation.mutate(v)}>
          <Form.Item
            name="currentPassword"
            label="Mot de passe actuel"
            rules={[{ required: true, message: 'Champ requis' }]}
          >
            <Input.Password />
          </Form.Item>

          <Form.Item name="newPassword" label="Nouveau mot de passe" rules={PASSWORD_RULES}>
            <PasswordStrengthInput placeholder="Nouveau mot de passe" />
          </Form.Item>

          <Button htmlType="submit" loading={pwdMutation.isPending}>
            Modifier le mot de passe
          </Button>
        </Form>
      </Card>
    </div>
  )
}
