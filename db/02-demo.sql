-- Только для новой демонстрационной базы. Не запускайте в рабочей sportclub.
-- 5 клиентов, 10 записей, 4 статуса, 5 категорий.
BEGIN;
INSERT INTO members(full_name,phone,email,membership_type) VALUES
('Анна Иванова','+7 900 111-22-33','anna@example.org','BASIC'),
('Иван Петров','+7 900 444-55-66','ivan@example.org','PREMIUM'),
('Ольга Сидорова','+7 900 222-33-44','olga@example.org','ANNUAL'),
('Дмитрий Волков','+7 900 333-44-55','dmitry@example.org','BASIC'),
('Елена Кузнецова','+7 900 555-66-77','elena@example.org','PREMIUM');
INSERT INTO training_registrations(member_id,training_name,trainer_name,training_date,start_time,duration_minutes,status,category)
SELECT m.id,d.training_name,d.trainer_name,CURRENT_DATE+d.day_offset,d.start_time,d.minutes,d.status,d.category
FROM (VALUES
('anna@example.org','Йога','Мария Соколова',7,TIME '10:00',60,'PLANNED','YOGA'),
('ivan@example.org','Силовая тренировка','Алексей Смирнов',8,TIME '18:00',90,'CONFIRMED','STRENGTH'),
('olga@example.org','Плавание','Николай Орлов',9,TIME '12:00',45,'PLANNED','SWIMMING'),
('dmitry@example.org','Кардио','Ирина Морозова',10,TIME '19:00',30,'CONFIRMED','CARDIO'),
('elena@example.org','Функциональная тренировка','Алексей Смирнов',11,TIME '17:00',75,'PLANNED','FUNCTIONAL'),
('anna@example.org','Плавание','Николай Орлов',-2,TIME '12:00',45,'COMPLETED','SWIMMING'),
('ivan@example.org','Кардио','Ирина Морозова',-3,TIME '19:00',30,'CANCELLED','CARDIO'),
('olga@example.org','Йога','Мария Соколова',-4,TIME '10:00',60,'COMPLETED','YOGA'),
('dmitry@example.org','Силовая тренировка','Алексей Смирнов',-5,TIME '18:00',90,'COMPLETED','STRENGTH'),
('elena@example.org','Функциональная тренировка','Ирина Морозова',-6,TIME '17:00',75,'CANCELLED','FUNCTIONAL')
) AS d(email,training_name,trainer_name,day_offset,start_time,minutes,status,category)
JOIN members m ON m.email=d.email;
COMMIT;
