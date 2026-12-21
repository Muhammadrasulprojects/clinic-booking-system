import { t } from '../i18n/index.js'
import Field from './Field.jsx'
import { formatPhoneInput } from '../utils/phone.js'

/**
 * Telefon maydoni (16.13): "+998" o'zi qo'yiladi, raqamlar yozish davomida "+998 90 123 45 67" ko'rinishida
 * guruhlanadi, harf kiritib bo'lmaydi. onChange odatdagi Field kabi {target: {name, value}} beradi.
 */
export default function PhoneField({ name = 'phone', value, onChange, label = t('Telefon'), hint, ...props }) {
  const change = (e) => onChange({ target: { name, value: formatPhoneInput(e.target.value) } })
  const focus = (e) => {
    if (!value) onChange({ target: { name, value: '+998 ' } })
    props.onFocus?.(e)
  }
  const blur = (e) => {
    if (String(value ?? '').trim() === '+998') onChange({ target: { name, value: '' } })
    props.onBlur?.(e)
  }
  return (
    <Field
      {...props}
      label={label}
      name={name}
      type="tel"
      inputMode="tel"
      autoComplete="tel"
      placeholder="+998 90 123 45 67"
      maxLength={17}
      value={value}
      onChange={change}
      onFocus={focus}
      onBlur={blur}
      hint={hint ?? t("O'zbekiston raqami: operator kodi va 7 raqam")}
    />
  )
}
