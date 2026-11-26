// Backenddagi har bir endpoint uchun bitta funksiya. Mavzular bo'yicha endpoints/ papkasida;
// sahifalar hammasini shu fayldan import qiladi: import { adminApi } from '../../api/endpoints.js'
export { authApi, securityApi, profileApi, familyApi, verifyApi } from './endpoints/account.js'
export { specialtyApi, doctorApi, queueApi } from './endpoints/public.js'
export { appointmentApi, portalApi } from './endpoints/patient.js'
export { doctorPanelApi, labApi } from './endpoints/doctor.js'
export { receptionApi, crmApi, packageApi, promoApi, stockApi, requestApi } from './endpoints/reception.js'
export { adminApi, adminScheduleApi } from './endpoints/admin.js'
