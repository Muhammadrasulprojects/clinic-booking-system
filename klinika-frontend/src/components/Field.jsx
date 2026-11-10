/**
 * Yorliq + boshqaruv elementi + xato matni.
 * as="input" (standart), "select" (children = <option>lar) yoki "textarea".
 * Qolgan props to'g'ridan-to'g'ri elementga beriladi.
 */
export default function Field({ label, error, hint, as = 'input', children, className = '', ...props }) {
  const id = props.id || props.name
  const common = { id, 'aria-invalid': !!error, ...props }

  let control
  if (as === 'select') control = <select {...common}>{children}</select>
  else if (as === 'textarea') control = <textarea rows={4} {...common} />
  else control = <input {...common} />

  return (
    <div className={`field${error ? ' field-invalid' : ''} ${className}`}>
      <label htmlFor={id}>{label}</label>
      {control}
      {error ? <p className="field-error">{error}</p> : hint ? <p className="field-hint">{hint}</p> : null}
    </div>
  )
}
