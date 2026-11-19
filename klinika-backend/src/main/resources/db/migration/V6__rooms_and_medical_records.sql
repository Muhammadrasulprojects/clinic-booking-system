-- ============ Xonalar: erkin matn o'rniga alohida ma'lumotnoma ============
CREATE TABLE rooms (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(20) NOT NULL UNIQUE,   -- masalan "204"
    description VARCHAR(150)                   -- masalan "2-qavat, UZI xonasi"
);

INSERT INTO rooms (name)
SELECT DISTINCT room FROM doctors WHERE room IS NOT NULL AND room <> '';

ALTER TABLE doctors ADD COLUMN room_id BIGINT REFERENCES rooms (id);
UPDATE doctors SET room_id = r.id FROM rooms r WHERE r.name = doctors.room;
ALTER TABLE doctors DROP COLUMN room;
CREATE INDEX idx_doctors_room ON doctors (room_id);

-- ============ Elektron tibbiy karta: har bir tashrif uchun bitta yozuv ============
CREATE TABLE medical_records (
    id              BIGSERIAL PRIMARY KEY,
    appointment_id  BIGINT    NOT NULL UNIQUE REFERENCES appointments (id),
    doctor_id       BIGINT    NOT NULL REFERENCES doctors (id),
    patient_id      BIGINT    NOT NULL REFERENCES users (id),
    complaints      TEXT,          -- bemor shikoyatlari
    diagnosis       TEXT,          -- tashxis (matn)
    icd10_code      VARCHAR(8),    -- XKT-10 kodi, masalan "I10"
    recommendations TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_medical_records_patient ON medical_records (patient_id);

-- Retseptdagi dorilar
CREATE TABLE prescription_items (
    id         BIGSERIAL PRIMARY KEY,
    record_id  BIGINT       NOT NULL REFERENCES medical_records (id) ON DELETE CASCADE,
    sort_order INTEGER      NOT NULL,
    drug_name  VARCHAR(150) NOT NULL,
    dosage     VARCHAR(100),   -- "500 mg"
    frequency  VARCHAR(100),   -- "kuniga 2 mahal, ovqatdan keyin"
    duration   VARCHAR(100),   -- "7 kun"
    note       VARCHAR(200)
);

CREATE INDEX idx_prescription_items_record ON prescription_items (record_id);

-- Avvalgi oddiy izohlar tibbiy kartaga ko'chiriladi
INSERT INTO medical_records (appointment_id, doctor_id, patient_id, recommendations)
SELECT id, doctor_id, patient_id, doctor_note
FROM appointments
WHERE doctor_note IS NOT NULL AND doctor_note <> '';

-- ============ XKT-10 (ICD-10) ma'lumotnomasi: eng ko'p uchraydigan tashxislar ============
CREATE TABLE icd10_codes (
    code VARCHAR(8) PRIMARY KEY,
    name VARCHAR(200) NOT NULL
);

INSERT INTO icd10_codes (code, name) VALUES
    ('D50', 'Temir tanqisligi anemiyasi'),
    ('E03', 'Gipotireoz'),
    ('E11', '2-tur qandli diabet'),
    ('E66', 'Semizlik'),
    ('G43', 'Migren'),
    ('G44', 'Bosh og''rig''ining boshqa sindromlari'),
    ('H10', 'Kon''yunktivit'),
    ('H52', 'Refraksiya va akkomodatsiya buzilishlari'),
    ('H66', 'O''rta quloq yallig''lanishi (otit)'),
    ('I10', 'Birlamchi arterial gipertenziya'),
    ('I20', 'Stenokardiya'),
    ('I25', 'Yurakning surunkali ishemik kasalligi'),
    ('I48', 'Bo''lmachalar fibrillyatsiyasi'),
    ('I50', 'Yurak yetishmovchiligi'),
    ('J00', 'O''tkir nazofaringit (shamollash)'),
    ('J02', 'O''tkir faringit'),
    ('J03', 'O''tkir tonzillit (angina)'),
    ('J06', 'Yuqori nafas yo''llarining o''tkir infeksiyasi'),
    ('J18', 'Pnevmoniya'),
    ('J20', 'O''tkir bronxit'),
    ('J30', 'Allergik rinit'),
    ('J45', 'Bronxial astma'),
    ('K02', 'Tish kariyesi'),
    ('K04', 'Pulpa va periapikal to''qimalar kasalliklari'),
    ('K05', 'Gingivit va parodont kasalliklari'),
    ('K21', 'Gastroezofageal reflyuks kasalligi'),
    ('K29', 'Gastrit va duodenit'),
    ('K30', 'Funksional dispepsiya'),
    ('L20', 'Atopik dermatit'),
    ('L23', 'Allergik kontakt dermatit'),
    ('L70', 'Husnbuzar (akne)'),
    ('M17', 'Tizza bo''g''imi artrozi (gonartroz)'),
    ('M42', 'Umurtqa osteoxondrozi'),
    ('M54', 'Bel va orqa og''rig''i (dorsalgiya)'),
    ('N30', 'Sistit'),
    ('N39', 'Siydik chiqarish tizimining boshqa kasalliklari'),
    ('R05', 'Yo''tal'),
    ('R50', 'Isitma'),
    ('R51', 'Bosh og''rig''i'),
    ('Z00', 'Umumiy tibbiy ko''rik');
