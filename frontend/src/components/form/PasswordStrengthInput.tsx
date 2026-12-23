import { Input, Progress, Typography } from 'antd'

const { Text } = Typography

function getStrength(pwd: string) {
  if (!pwd) return null
  let score = 0
  if (pwd.length >= 8)           score++
  if (/[A-Z]/.test(pwd))         score++
  if (/[0-9]/.test(pwd))         score++
  if (/[^A-Za-z0-9]/.test(pwd))  score++
  const levels = [
    { percent: 25,  color: '#ff4d4f', label: 'Faible' },
    { percent: 50,  color: '#faad14', label: 'Moyen' },
    { percent: 75,  color: '#1677ff', label: 'Bon' },
    { percent: 100, color: '#52c41a', label: 'Fort' },
  ]
  return levels[score - 1] ?? { percent: 10, color: '#ff4d4f', label: 'Trop court' }
}

interface Props {
  value?: string
  onChange?: (val: string) => void
  placeholder?: string
}

// Fully controlled — Form.Item injects value/onChange automatically
export default function PasswordStrengthInput({ value, onChange, placeholder }: Props) {
  const current = value ?? ''
  const strength = getStrength(current)

  return (
    <div>
      <Input.Password
        value={current}
        onChange={(e) => onChange?.(e.target.value)}
        placeholder={placeholder}
      />
      {current && strength && (
        <div style={{ marginTop: 6 }}>
          <Progress
            percent={strength.percent}
            strokeColor={strength.color}
            showInfo={false}
            size="small"
          />
          <Text style={{ fontSize: 12, color: strength.color }}>
            Force : {strength.label}
          </Text>
        </div>
      )}
    </div>
  )
}

export const PASSWORD_RULES = [
  { required: true, message: 'Champ requis' },
  { min: 8, message: 'Minimum 8 caractères' },
  {
    pattern: /^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9])/,
    message: 'Doit contenir une majuscule, un chiffre et un caractère spécial',
  },
]

export const EMAIL_RULES = [
  { required: true, message: 'Champ requis' },
  {
    pattern: /^[\w.+\-]+@edu\.uiz\.ac\.ma$/,
    message: "L'email doit se terminer par @edu.uiz.ac.ma",
  },
]
