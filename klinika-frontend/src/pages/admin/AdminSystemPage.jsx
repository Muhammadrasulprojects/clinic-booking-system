import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import Kpi from '../../components/Kpi.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import ErrorsPanel from './ErrorsPanel.jsx'
import { formatDate, formatDateTime, formatSize, parseLocal } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

// Tiklash sinovi natijasi (backup konteyneri kod bilan yozadi; matni shu yerda tarjima qilinadi)
const RESTORE = {
  failed: t("nusxani tiklab bo'lmadi"),
  mismatch: t("tiklangan bazadagi ma'lumot asl bazaga mos kelmadi"),
}
const DAY = 86400000

/**
 * Tizim holati, oddiy tilda: 1) zaxira nusxa bormi va yangimi, 2) zaxira xizmati ishlayaptimi,
 * 3) audit jurnali arxivi. Muammo bo'lsa, tepada qizil ogohlantirish va nima qilish kerakligi chiqadi.
 */
export default function AdminSystemPage() {
  const { data, error, loading, reload } = useLoad(() => adminApi.system(), [], 'admin:system')
  const [notice, setNotice] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [confirmArchive, setConfirmArchive] = useState(false)

  const runBackup = async () => {
    setBusy(true)
    setActionError(null)
    try {
      await adminApi.runBackup()
      setNotice(t("So'rov yuborildi: zaxira nusxa bir daqiqa ichida boshlanadi. Natijani shu sahifada ko'rasiz."))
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

      {loading && !data ? <Loading /> : data && (
        <div className={`stack${loading ? ' is-refreshing' : ''}`}>
          <BackupPanel backups={data.backups} compose={data.compose ?? 'docker compose'} busy={busy} onRun={runBackup}
            onError={setActionError} />
          <ErrorsPanel />
          <AuditPanel audit={data.audit} onArchive={() => setConfirmArchive(true)} />
        </div>
      )}

      {confirmArchive && (
        <ConfirmDialog
          title={t("Eski yozuvlarni arxivlash")}
          confirmText={t("Arxivlash")}
          onClose={() => setConfirmArchive(false)}
          onConfirm={async () => {
            const res = await adminApi.archiveAudit()
            setNotice(t("{0} ta yozuv arxivga ko'chirildi", { 0: res.moved }))
            reload()
          }}
        >
          {t("{0} kundan eski jurnal yozuvlari arxiv jadvaliga ko'chiriladi. Ular o'chmaydi va zaxira nusxaga kiradi, faqat \"Jurnal\" sahifasida ko'rinmaydi. Bu har kecha avtomatik ham bajariladi.", { 0: data.audit.retentionDays })}
        </ConfirmDialog>
      )}
    </div>
  )
}

function BackupPanel({ backups, compose, busy, onRun, onError }) {
  const [downloading, setDownloading] = useState(null)
  // Eng yangi baza nusxasi (.dump): "Oxirgi nusxani yuklab olish" tugmasi shuni beradi
  const latest = backups.files.find((f) => f.name.endsWith('.dump') && !f.name.startsWith('before-restore'))
  const download = async (key, fn) => {
    setDownloading(key)
    onError(null)
    try {
      await fn()
    } catch (err) {
      onError(err.message)
    } finally {
      setDownloading(null)
    }
  }
  const last = backups.last
  const lastOk = last?.ok === true
  const age = last?.time ? Date.now() - parseLocal(last.time).getTime() : null
  const old = age !== null && age > 2 * DAY
  const stopped = backups.alive === false
  const stuck = backups.requested && backups.requestedAt && Date.now() - parseLocal(backups.requestedAt).getTime() > 5 * 60000
  return (
    <section className="panel stack">
      <div className="page-head">
        <h2>{t("Zaxira nusxalar")}</h2>
        {backups.available && (
          <button type="button" className="btn btn-primary" onClick={onRun} disabled={busy || (backups.requested && !stuck)}>
            {backups.requested && !stuck ? t("Navbatda…") : t("Hozir nusxa olish")}
          </button>
        )}
      </div>

      {!backups.available ? (
        <Alert tone="info">
          {t("Zaxira xizmati ulanmagan. Klinikani docker compose bilan ishga tushiring: \"backup\" konteyneri har kuni 02:30 da baza va fayllardan nusxa oladi.")}
        </Alert>
      ) : (
        <>
          <p className="muted measure">
            {t("Har kuni 02:30 da avtomatik: oxirgi 7 kunlik va 4 haftalik nusxa saqlanadi. Har bir nusxa vaqtinchalik bazaga tiklab tekshiriladi. Nusxalarni vaqti-vaqti bilan boshqa diskka (yoki fleshkaga) ham ko'chirib qo'ying.")}
          </p>
          {(stopped || stuck) && (
            <Alert>
              {t("Zaxira xizmati javob bermayapti (oxirgi signal: {0}). klinika-backend papkasida buyruqni bajaring:", { 0: backups.heartbeatAt ? formatDateTime(backups.heartbeatAt) : '—' })}
              <pre className="code-block">{`${compose} up -d backup`}</pre>
            </Alert>
          )}
          {last ? (
            <>
              <Alert tone={lastOk && last.restoreCheck === 'ok' && !old ? 'success' : 'error'}>
                {!lastOk || last.restoreCheck !== 'ok'
                  ? t("Oxirgi nusxa muvaffaqiyatsiz: {0}. Texnik ma'lumot pastda.", { 0: RESTORE[last.restoreCheck] ?? t("nusxa olinmadi (baza ishlayaptimi?)") })
                  : old
                    ? t("Oxirgi muvaffaqiyatli nusxa {0} kun oldin olingan. Zaxira xizmatini tekshiring.", { 0: Math.floor(age / DAY) })
                    : t("Hammasi joyida: oxirgi nusxa olindi va tiklash sinovidan o'tdi.")}
              </Alert>
              {last.message && (!lastOk || last.restoreCheck !== 'ok') && <p className="muted small mono">{last.message}</p>}
              <dl className="kpis">
                <Kpi label={t("Oxirgi nusxa")} value={formatDateTime(last.time)} />
                <Kpi label={t("Hajmi")} value={formatSize(last.sizeBytes ?? 0)} hint={t("{0} soniyada", { 0: last.durationSeconds ?? '—' })} />
                <Kpi label={t("Tekshiruv")} value={last.appointments ?? '—'} hint={t("qabul tiklandi, {0} ta jadval", { 0: last.tables ?? '—' })} />
                <Kpi label={t("Jami joy")} value={formatSize(backups.totalBytes)} hint={t("{0} ta fayl", { 0: backups.files.length })} />
              </dl>
            </>
          ) : (
            <p className="muted">{t("Hali nusxa olinmagan.")}</p>
          )}

          <div className="copy-box">
            <h3 className="h4">{t("Nusxani kompyuterdan tashqariga ko'chirish")}</h3>
            <p className="muted small">
              {t("Kompyuter buzilsa yoki o'g'irlansa, undagi nusxalar ham yo'qoladi. Haftada bir marta ikkala faylni yuklab olib, flesh-xotira yoki Google Drive'ga saqlang. Ularda bemorlarning ma'lumotlari bor: hech kimga bermang.")}
            </p>
            <div className="row-actions">
              <button type="button" className="btn btn-primary" disabled={!latest || downloading !== null}
                onClick={() => download('latest', () => adminApi.downloadBackup(latest.name))}>
                {downloading === 'latest' ? t("Yuklanmoqda") : t("Bazani yuklab olish")}
              </button>
              <button type="button" className="btn btn-ghost" disabled={downloading !== null}
                onClick={() => download('files', () => adminApi.downloadFilesZip())}>
                {downloading === 'files' ? t("Yuklanmoqda") : t("Yuklangan fayllarni yuklab olish (ZIP)")}
              </button>
            </div>
            {latest && <p className="muted small">{t("Baza: oxirgi nusxa, {0}", { 0: formatDateTime(latest.createdAt) })}</p>}
          </div>

          {backups.files.length > 0 && (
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
                        <span className={`badge ${f.kind === 'weekly' ? 'badge-confirmed' : 'badge-muted'}`}>
                          {f.kind === 'weekly' ? t("haftalik") : t("kunlik")}
                        </span>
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
          )}
          <details>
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
        </>
      )}
    </section>
  )
}

function AuditPanel({ audit, onArchive }) {
  return (
    <section className="panel stack">
      <div className="page-head">
        <h2>{t("Audit jurnali")}</h2>
        <button type="button" className="btn btn-ghost" onClick={onArchive}>{t("Arxivlash")}</button>
      </div>
      <p className="muted measure">
        {t("{0} kundan eski yozuvlar har kecha arxiv jadvaliga ko'chiriladi: jurnal sahifasi tez ishlaydi, tarix esa saqlanadi.", { 0: audit.retentionDays })}
      </p>
      <dl className="kpis">
        <Kpi label={t("Jurnalda")} value={audit.live} hint={audit.oldestLive ? t("{0} dan beri", { 0: formatDate(audit.oldestLive) }) : null} />
        <Kpi label={t("Arxivda")} value={audit.archived} hint={audit.oldestArchived ? t("{0} dan beri", { 0: formatDate(audit.oldestArchived) }) : null} />
      </dl>
    </section>
  )
}
