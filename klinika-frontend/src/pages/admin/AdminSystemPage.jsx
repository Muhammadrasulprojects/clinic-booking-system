import { useState } from 'react'
import { adminApi } from '../../api/endpoints.js'
import { useLoad } from '../../hooks/useLoad.js'
import Loading from '../../components/Loading.jsx'
import Alert from '../../components/Alert.jsx'
import Kpi from '../../components/Kpi.jsx'
import ConfirmDialog from '../../components/ConfirmDialog.jsx'
import { formatDate, formatDateTime, formatSize } from '../../utils/format.js'
import { t } from '../../i18n/index.js'

/** Tizim holati: kundalik zaxira nusxalar va audit jurnali arxivi. */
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
          <BackupPanel backups={data.backups} busy={busy} onRun={runBackup} />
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

function BackupPanel({ backups, busy, onRun }) {
  const last = backups.last
  const lastOk = last?.ok === true
  return (
    <section className="panel stack">
      <div className="page-head">
        <h2>{t("Zaxira nusxalar")}</h2>
        {backups.available && (
          <button type="button" className="btn btn-primary" onClick={onRun} disabled={busy || backups.requested}>
            {backups.requested ? t("Navbatda…") : t("Hozir nusxa olish")}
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
          {last ? (
            <>
              <Alert tone={lastOk && last.restoreCheck === 'ok' ? 'success' : 'error'}>
                {lastOk
                  ? last.restoreCheck === 'ok'
                    ? t("Oxirgi nusxa muvaffaqiyatli va tiklash sinovidan o'tdi.")
                    : t("Nusxa olindi, lekin tiklash sinovi muvaffaqiyatsiz: {0}", { 0: last.message ?? last.restoreCheck })
                  : t("Oxirgi urinish muvaffaqiyatsiz: {0}", { 0: last.message ?? '—' })}
              </Alert>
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

          {backups.files.length > 0 && (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>{t("Fayl")}</th>
                    <th>{t("Vaqti")}</th>
                    <th>{t("Hajmi")}</th>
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
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <details>
            <summary>{t("Nusxadan qanday tiklanadi?")}</summary>
            <pre className="code-block">{`docker compose stop api
docker compose exec backup sh /backup/restore.sh <fayl-nomi>.dump
docker compose start api`}</pre>
            <p className="muted small">
              {t("Tiklashdan oldin hozirgi baza \"before-restore\" nomi bilan alohida saqlanadi.")}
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
