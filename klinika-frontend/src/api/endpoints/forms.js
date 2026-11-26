

/** Fayl yuklash uchun FormData: nom va faylning o'zi. */
export function labForm(title, file) {
  const form = new FormData()
  form.append('title', title)
  form.append('file', file)
  return form
}
