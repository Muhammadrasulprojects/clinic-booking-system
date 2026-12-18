import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import ErrorsPanel from './ErrorsPanel.jsx'
import MailPanel from './MailPanel.jsx'
import { formatDateTime, formatSize, parseLocal } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

// Tiklash sinovi natijasi (backup konteyneri kod bilan yozadi; matni shu yerda tarjima qilinadi)
const RESTORE = {
  failed: t("nusxani tiklab bo'lmadi"),
  mismatch: t("tiklangan bazadagi ma'lumot asl bazaga mos kelmadi"),
}
const DAY = 86400000

/**
 * Tizim (16.12, soddalashtirilgan): email, so'ng "Ma'lumotlar xavfsizligi" — uch qadam:
 *  1) nusxa har kuni o'zi olinadi (kerak bo'lsa "Hozir nusxa olish", jarayon shu yerda ko'rinadi);
 *  2) bitta tugma — to'liq nusxa (baza + fayllar + yo'riqnoma) bitta ZIP faylda, flesh-xotiraga saqlash uchun;
 *  3) bazada nima saqlanayotgani: hech narsa o'chmaydi — jurnal butun tarixi bilan, "o'chirilgan" fayllar ham.
 */
export default function AdminSystemPage() {
  const { data, error, loading, reload } = useLoad(() => adminApi.system(), [], 'admin:system')
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [busy, setBusy] = useState(false)

  // Nusxa so'ralgan bo'lsa, natija chiqquncha sahifa har 5 soniyada o'zi yangilanadi
  const requested = data?.backups?.requested
  const lastTime = data?.backups?.last?.time
  const [waitingFrom, setWaitingFrom] = useState(null)
  useEffect(() => {
    if (!requested && !waitingFrom) return undefined
    const timer = setTimeout(reload, 5000)
    return () => clearTimeout(timer)
  }, [requested, waitingFrom, data, reload])
  useEffect(() => {
    if (waitingFrom && lastTime && lastTime !== waitingFrom.lastTime && !requested) {
      setWaitingFrom(null)
      setNotice(t("Yangi nusxa tayyor va tiklash sinovidan o'tdi. Endi uni yuklab olib, kompyuterdan tashqarida saqlang."))
    }
  }, [lastTime, requested, waitingFrom])

  const runBackup = async () => {
    setBusy(true)
    setActionError(null)
    try {
      await adminApi.runBackup()
      setWaitingFrom({ lastTime: lastTime ?? null })
      reload()
    } catch (err) {
      setActionError(err.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="container page">
      <div className="page-head">
        <h1>{t("Tizim")}</h1>
        <button type="button" className="btn btn-ghost" onClick={reload} disabled={loading}>{t("Yangilash")}</button>
      </div>
      <Alert tone="success" onClose={() => setNotice(null)}>{notice}</Alert>
      <Alert onClose={() => setActionError(null)}>{actionError}</Alert>
      <Alert>{error?.message}</Alert>

      <MailPanel />

      {loading && !data ? <Loading /> : data && (
        <div className={`stack${loading ? ' is-refreshing' : ''}`}>
          <SafetyPanel data={data} busy={busy} waiting={Boolean(waitingFrom) || requested} onRun={runBackup}
            onError={setActionError} onNotice={setNotice} reload={reload} />
          <DeletedFilesPanel onNotice={setNotice} onError={setActionError} />
          <ErrorsPanel />
        </div>
      )}
    </div>
  )
}

function SafetyPanel({ data, busy, waiting, onRun, onError, onNotice, reload }) {
  const { backups, audit, compose = 'docker compose' } = data
  const inv = data.data
  const [downloading, setDownloading] = useState(null)
  const latest = backups.files.find((f) => f.name.endsWith('.dump') && !f.name.startsWith('before-restore'))
  const last = backups.last
  const healthy = last?.ok === true && last.restoreCheck === 'ok'
  const age = last?.time ? Date.now() - parseLocal(last.time).getTime() : null
  const old = age !== null && age > 2 * DAY
  const stopped = backups.alive === false
  const stuck = backups.requested && backups.requestedAt && Date.now() - parseLocal(backups.requestedAt).getTime() > 5 * 60000
  const lastDownload = inv?.lastDownload ? parseLocal(inv.lastDownload) : null
  const downloadAge = lastDownload ? Math.floor((Date.now() - lastDownload.getTime()) / DAY) : null

  const download = async (key, fn) => {
    setDownloading(key)
    onError(null)
    try {
      await fn()
      if (key === 'full') {
        onNotice(t("To'liq nusxa yuklab olindi. Uni flesh-xotira yoki shaxsiy bulutli diskka ko'chiring va hech kimga bermang."))
        reload()
      }
    } catch (err) {
      onError(err.message)
    } finally {
      setDownloading(null)
    }
  }

  const status = !backups.available ? 'off'
    : stopped || stuck ? 'stopped'
      : !last ? 'none'
        : !healthy ? 'failed'
          : old ? 'old' : 'ok'

  return (
    <section className="panel stack safety" aria-labelledby="safety-title">
      <div>
        <h2 id="safety-title">{t("Ma'lumotlar xavfsizligi")}</h2>
        <p className="muted measure">{t("Uch qadam: nusxa o'zi olinadi, siz uni haftada bir marta yuklab olib tashqarida saqlaysiz, bazadagi hech narsa o'chmaydi.")}</p>
      </div>

      <div className={`safety-status is-${status}`} role="status">
        <span className="safety-dot" aria-hidden="true" />
        <span>
          {status === 'off' && t("Zaxira xizmati ulanmagan. Klinikani docker compose bilan ishga tushiring: \"backup\" konteyneri har kuni 02:30 da baza va fayllardan nusxa oladi.")}
          {status === 'stopped' && t("Zaxira xizmati javob bermayapti (oxirgi signal: {0}).", { 0: backups.heartbeatAt ? formatDateTime(backups.heartbeatAt) : '—' })}
          {status === 'none' && t("Hali nusxa olinmagan.")}
          {status === 'failed' && t("Oxirgi nusxa muvaffaqiyatsiz: {0}. Texnik ma'lumot pastda.", { 0: RESTORE[last.restoreCheck] ?? t("nusxa olinmadi (baza ishlayaptimi?)") })}
          {status === 'old' && t("Oxirgi muvaffaqiyatli nusxa {0} kun oldin olingan. Zaxira xizmatini tekshiring.", { 0: Math.floor(age / DAY) })}
          {status === 'ok' && t("Hammasi joyida: oxirgi nusxa {0} olindi va tiklash sinovidan o'tdi.", { 0: formatDateTime(last.time) })}
        </span>
      </div>
      {status === 'stopped' && (
        <>
          <p className="muted small">{t("klinika-backend papkasida buyruqni bajaring:")}</p>
          <pre className="code-block">{`${compose} up -d backup`}</pre>
        </>
      )}
      {last?.message && !healthy && <p className="muted small mono">{last.message}</p>}

      {backups.available && (
        <ol className="safety-steps">
          <li className="safety-step">
            <span className="safety-num" aria-hidden="true">1</span>
            <div className="safety-body">
              <h3 className="h4">{t("Nusxa avtomatik olinadi")}</h3>
              <p className="muted small">{t("Har kuni 02:30 da. Saqlanadi: oxirgi 7 kunlik, 4 haftalik va 12 oylik nusxa. Har bir nusxa tiklab tekshiriladi.")}</p>
              {last && (
                <p className="small">
                  {t("Oxirgi nusxa")}: <strong>{formatDateTime(last.time)}</strong> · {formatSize(last.sizeBytes ?? 0)}
                </p>
              )}
              <button type="button" className="btn btn-ghost btn-sm" onClick={onRun} disabled={busy || (waiting && !stuck)}>
                {waiting && !stuck ? <><span className="upload-spin" aria-hidden="true" />{t("Nusxa olinmoqda…")}</> : t("Hozir nusxa olish")}
              </button>
              {waiting && !stuck && <p className="muted small">{t("Bir daqiqa ichida boshlanadi, odatda 1–2 daqiqa davom etadi. Sahifa o'zi yangilanadi.")}</p>}
            </div>
          </li>
          <li className="safety-step is-key">
            <span className="safety-num" aria-hidden="true">2</span>
            <div className="safety-body">
              <h3 className="h4">{t("Kompyuterdan tashqarida saqlang")}</h3>
              <p className="muted small">{t("Kompyuter buzilsa yoki o'g'irlansa, undagi nusxalar ham yo'qoladi. Haftada bir marta bitta ZIP faylni yuklab olib, flesh-xotira yoki Google Drive'ga saqlang: ichida baza, barcha fayllar va tiklash yo'riqnomasi bor.")}</p>
              <p className={`small${downloadAge === null || downloadAge > 7 ? ' safety-warn' : ''}`}>
                {lastDownload
                  ? t("Oxirgi marta yuklab olingan: {0} ({1} kun oldin)", { 0: formatDateTime(inv.lastDownload), 1: downloadAge })
                  : t("Hali birorta marta yuklab olinmagan.")}
              </p>
              <button type="button" className="btn btn-primary" disabled={!latest || downloading !== null}
                onClick={() => download('full', () => adminApi.downloadFullBackup())}>
                {downloading === 'full' ? <><span className="upload-spin" aria-hidden="true" />{t("Tayyorlanmoqda")}</> : t("To'liq nusxani yuklab olish (ZIP)")}
              </button>
            </div>
          </li>
          <li className="safety-step">
            <span className="safety-num" aria-hidden="true">3</span>
            <div className="safety-body">
              <h3 className="h4">{t("Hech narsa o'chmaydi")}</h3>
              <p className="muted small">{t("Bazada saqlanmoqda (hammasi har bir nusxaga kiradi):")}</p>
              {inv && (
                <dl className="inventory">
                  <div><dt>{t("Bemorlar")}</dt><dd>{fmt(inv.counts.patients)}</dd></div>
                  <div><dt>{t("Oila a'zolari")}</dt><dd>{fmt(inv.counts.family)}</dd></div>
                  <div><dt>{t("Qabullar")}</dt><dd>{fmt(inv.counts.appointments)}</dd></div>
                  <div><dt>{t("Tibbiy yozuvlar")}</dt><dd>{fmt(inv.counts.records)}</dd></div>
                  <div><dt>{t("To'lovlar")}</dt><dd>{fmt(inv.counts.payments)}</dd></div>
                  <div><dt>{t("Tahlil fayllari")}</dt><dd>{fmt(inv.counts.labFiles)}</dd></div>
                  <div><dt>{t("Ma'lumotnomalar")}</dt><dd>{fmt(inv.counts.certificates)}</dd></div>
                  <div><dt>{t("Jurnal yozuvlari")}</dt><dd><Link to="/admin/audit">{fmt(inv.counts.audit)}</Link></dd></div>
                </dl>
              )}
              <p className="muted small">
                {t("Jurnal butun tarixi bilan “Jurnal” sahifasida ko'rinadi va Excel'ga yuklab olinadi ({0} kundan eski yozuvlar tezlik uchun arxiv qismida turadi, o'chmaydi).", { 0: audit.retentionDays })}
              </p>
            </div>
          </li>
        </ol>
      )}

      {backups.files.length > 0 && (
        <details className="smooth">
          <summary>{t("Barcha nusxalar ({0} ta, jami {1})", { 0: backups.files.length, 1: formatSize(backups.totalBytes) })}</summary>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>{t("Fayl")}</th>
                  <th>{t("Vaqti")}</th>
                  <th>{t("Hajmi")}</th>
                  <th aria-label={t("Amallar")} />
                </tr>
              </thead>
              <tbody>
                {backups.files.map((f) => (
                  <tr key={`${f.kind}/${f.name}`}>
                    <td>
                      <div className="mono small">{f.name}</div>
                      <span className={`badge ${f.kind === 'daily' ? 'badge-muted' : 'badge-confirmed'}`}>{KIND[f.kind] ?? f.kind}</span>
                    </td>
                    <td className="nowrap">{formatDateTime(f.createdAt)}</td>
                    <td className="nowrap">{formatSize(f.sizeBytes)}</td>
                    <td className="nowrap">
                      <button type="button" className="btn btn-ghost btn-sm" disabled={downloading !== null}
                        onClick={() => download(f.name, () => adminApi.downloadBackup(f.name))}>
                        {downloading === f.name ? t("Yuklanmoqda") : t("Yuklab olish")}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </details>
      )}
      {backups.available && (
        <details className="smooth">
          <summary>{t("Nusxadan qanday tiklanadi?")}</summary>
          <ol className="muted small restore-steps">
            <li>{t("Kompyuterda PowerShell'ni oching va klinika-backend papkasiga o'ting.")}</li>
            <li>{t("Quyidagi uchta buyruqni ketma-ket bajaring (nusxa nomini jadvaldan oling):")}</li>
          </ol>
          <pre className="code-block">{`${compose} stop api
${compose} exec backup sh /backup/restore.sh ${latest?.name ?? '<fayl-nomi>.dump'}
${compose} start api`}</pre>
          <p className="muted small">
            {t("Tiklashdan oldin hozirgi baza \"before-restore\" nomi bilan alohida saqlanadi, ya'ni xato tiklasangiz ham qaytarish mumkin. Yuklab olingan nusxani tiklash uchun uni avval klinika-backend\\backups\\daily papkasiga qo'ying.")}
          </p>
        </details>
      )}
    </section>
  )
}

/** Shifokor "o'chirgan" tahlil fayllari: ular saqlanadi, admin ko'radi va bir bosishda qaytaradi. */
function DeletedFilesPanel({ onNotice, onError }) {
  const { data, reload } = useLoad(() => adminApi.deletedFiles().catch(() => []), [], 'admin:deleted-files')
  if (!data || data.length === 0) return null
  const restore = async (f) => {
    onError(null)
    try {
      await adminApi.restoreFile(f.id)
      onNotice(t("{0}: fayl qaytarildi, bemor va shifokor yana ko'radi", { 0: f.title }))
      reload()
    } catch (err) {
      onError(err.message)
    }
  }
  return (
    <section className="panel stack" aria-labelledby="deleted-title">
      <div>
        <h2 id="deleted-title">{t("O'chirilgan fayllar ({0})", { 0: data.length })}</h2>
        <p className="muted measure">{t("Shifokor o'chirgan tahlil fayllari aslida saqlanadi: kerak bo'lsa ochib ko'ring yoki qaytaring.")}</p>
      </div>
      <ul className="plain-list">
        {data.map((f) => (
          <li key={f.id} className="plain-row">
            <span className="grow">
              <strong>{f.title}</strong> <span className="muted small">· {f.patientName} · {formatSize(f.sizeBytes)}</span>
              <br />
              <span className="muted small">
                {t("Yuklagan: {0}, {1}", { 0: f.uploadedByName, 1: formatDateTime(f.createdAt) })}
                {' · '}
                {t("O'chirgan: {0}, {1}", { 0: f.deletedByName ?? '—', 1: formatDateTime(f.deletedAt) })}
              </span>
            </span>
            <span className="row-actions">
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => adminApi.deletedFile(f).catch((e) => onError(e.message))}>{t("Ochish")}</button>
              <button type="button" className="btn btn-primary btn-sm" onClick={() => restore(f)}>{t("Qaytarish")}</button>
            </span>
          </li>
        ))}
      </ul>
    </section>
  )
}

const KIND = { daily: t("kunlik"), weekly: t("haftalik"), monthly: t("oylik") }
const fmt = (n) => (n ?? 0).toLocaleString('ru-RU').replace(/\u00a0/g, ' ')
