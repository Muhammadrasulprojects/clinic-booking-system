import { t } from '../../i18n/index.js'

/** Ombor sahifalarida ishlatiladigan nomlar va yordamchilar. */

export const KINDS = { DRUG: t("Dori"), SUPPLY: t("Sarf materiali") }

export const MOVEMENT = { RECEIPT: t("Kirim"), DISPENSE: t("Berildi"), WRITE_OFF: t("Hisobdan chiqarildi"), ADJUST: t("Inventarizatsiya") }

export const qty = (v) => String(Number(v)) // 10.00 -> "10"
