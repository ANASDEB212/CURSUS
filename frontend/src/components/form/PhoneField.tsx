import PhoneInput from 'react-phone-input-2'
import 'react-phone-input-2/lib/style.css'

interface Props {
  value?: string
  onChange?: (val: string) => void
}

export default function PhoneField({ value, onChange }: Props) {
  return (
    <PhoneInput
      country="ma"
      value={(value ?? '').replace(/^\+/, '')}
      onChange={(v) => onChange?.('+' + v)}
      enableSearch
      searchPlaceholder="Rechercher..."
      inputStyle={{
        width: '100%',
        height: 32,
        fontSize: 14,
        borderRadius: 6,
        border: '1px solid #d9d9d9',
      }}
      buttonStyle={{ borderRadius: '6px 0 0 6px', border: '1px solid #d9d9d9' }}
    />
  )
}
