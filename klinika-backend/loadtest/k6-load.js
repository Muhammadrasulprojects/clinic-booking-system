// BaxaMed yuklama sinovi (k6). Ishga tushirish: loadtest/README.md
//
// Uch xil foydalanuvchi bir vaqtda ishlaydi:
//  - mehmonlar: shifokorlar ro'yxati, profil, bo'sh vaqtlar (eng ko'p trafik);
//  - bemorlar: o'z qabullari va tibbiy kartasi;
//  - administrator: rahbar hisoboti va moliya hisoboti (og'ir so'rovlar).
// Chegara (thresholds) bajarilmasa, k6 xato kodi bilan tugaydi: natija aniq "o'tdi / o'tmadi".
import http from 'k6/http'
import { check, group, sleep } from 'k6'

const BASE = __ENV.BASE_URL || 'http://localhost:8080'
const ADMIN_EMAIL = __ENV.ADMIN_EMAIL || 'admin@klinika.uz'
const ADMIN_PASSWORD = __ENV.ADMIN_PASSWORD || 'Admin12345'
const SCALE = Number(__ENV.SCALE || 1) // 2 = ikki baravar ko'p foydalanuvchi

export const options = {
  scenarios: {
    guests: {
      executor: 'ramping-vus',
      exec: 'guest',
      stages: [
        { duration: '30s', target: 30 * SCALE },
        { duration: '1m', target: 60 * SCALE },
        { duration: '30s', target: 0 },
      ],
    },
    patients: {
      executor: 'constant-vus',
      exec: 'patient',
      vus: 20 * SCALE,
      duration: '2m',
    },
    admins: {
      executor: 'constant-vus',
      exec: 'admin',
      vus: 2,
      duration: '2m',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],                                   // xatolar 1% dan kam
    'http_req_duration{kind:public}': ['p(95)<300'],                  // ochiq sahifalar: 95% so'rov 0.3 s ichida
    'http_req_duration{kind:patient}': ['p(95)<400'],
    'http_req_duration{kind:report}': ['p(95)<2000'],                 // og'ir hisobotlar: 2 s ichida
  },
}

const json = { headers: { 'Content-Type': 'application/json' } }
const auth = (token) => ({ headers: { Authorization: `Bearer ${token}` } })
const day = (offset) => new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10)

export function setup() {
  const admin = http.post(`${BASE}/api/auth/login`, JSON.stringify({ email: ADMIN_EMAIL, password: ADMIN_PASSWORD }), json)
  check(admin, { 'admin kirdi': (r) => r.status === 200 })
  // Sinov bemorlari: har ishga tushishda yangi (bazada "loadtest-" bilan boshlanadi)
  const run = Date.now()
  const patients = []
  for (let i = 0; i < 10; i++) {
    const res = http.post(`${BASE}/api/auth/register`, JSON.stringify({
      email: `loadtest-${run}-${i}@test.uz`, password: 'LoadTest12345', fullName: `Yuklama Sinov ${i}`, phone: null, lang: 'uz',
    }), json)
    if (res.status === 200) patients.push(res.json('token'))
  }
  const doctors = http.get(`${BASE}/api/doctors?size=50`).json('content') || []
  return { adminToken: admin.json('token'), patients, doctorIds: doctors.map((d) => d.id) }
}

export function guest(data) {
  group('mehmon', () => {
    const tags = { tags: { kind: 'public' } }
    check(http.get(`${BASE}/api/specialties`, tags), { 'mutaxassisliklar 200': (r) => r.status === 200 })
    check(http.get(`${BASE}/api/doctors?page=0&size=12`, tags), { 'shifokorlar 200': (r) => r.status === 200 })
    if (data.doctorIds.length) {
      const id = data.doctorIds[Math.floor(Math.random() * data.doctorIds.length)]
      check(http.get(`${BASE}/api/doctors/${id}`, tags), { 'profil 200': (r) => r.status === 200 })
      const slots = http.get(`${BASE}/api/doctors/${id}/slots?date=${day(1 + Math.floor(Math.random() * 7))}`, tags)
      check(slots, { "bo'sh vaqtlar 200": (r) => r.status === 200 })
    }
  })
  sleep(1 + Math.random() * 2) // odam sahifani o'qiydi
}

export function patient(data) {
  if (!data.patients.length) return
  const token = data.patients[__VU % data.patients.length]
  const p = { ...auth(token), tags: { kind: 'patient' } }
  group('bemor', () => {
    check(http.get(`${BASE}/api/appointments/my?scope=upcoming`, p), { 'qabullarim 200': (r) => r.status === 200 })
    check(http.get(`${BASE}/api/appointments/records`, p), { 'karta 200': (r) => r.status === 200 })
    check(http.get(`${BASE}/api/appointments/health-profile`, p), { "sog'liq profili 200": (r) => r.status === 200 })
    check(http.get(`${BASE}/api/appointments/invite`, p), { 'taklif 200': (r) => r.status === 200 })
  })
  sleep(2 + Math.random() * 3)
}

export function admin(data) {
  const p = { ...auth(data.adminToken), tags: { kind: 'report' } }
  group('admin', () => {
    const from = day(-29)
    const to = day(0)
    check(http.get(`${BASE}/api/admin/reports/management?from=${from}&to=${to}`, p), { 'rahbar hisoboti 200': (r) => r.status === 200 })
    check(http.get(`${BASE}/api/admin/reports?from=${from}&to=${to}`, p), { 'moliya hisoboti 200': (r) => r.status === 200 })
    check(http.get(`${BASE}/api/admin/stats`, p), { 'statistika 200': (r) => r.status === 200 })
  })
  sleep(5)
}
