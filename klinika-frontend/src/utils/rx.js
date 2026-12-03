import { t } from '../i18n/index.js'

/** Qanday ichish: shifokor matn yozgan bo'lsa o'sha, bo'lmasa "Kuniga N mahal". */
export function howOften(item) {
  if (item.frequency) return item.frequency
  return item.timesPerDay ? t("Kuniga {0} mahal", { 0: item.timesPerDay }) : null
}

/** Necha kun: shifokor matn yozgan bo'lsa o'sha, bo'lmasa "N kun". */
export function howLong(item) {
  if (item.duration) return item.duration
  return item.days ? t("{0} kun", { 0: item.days }) : null
}

/** Bitta dori bitta qatorda: "500 mg · Kuniga 2 mahal · 5 kun · ovqatdan keyin". */
export function drugDetails(item) {
  return [item.dosage, howOften(item), howLong(item), item.note].filter(Boolean).join(' · ')
}
