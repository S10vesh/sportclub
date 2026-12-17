# База КР №1 и миграции КР №3

## Что сохранено

V1__kr1_schema.sql повторяет исходную схему db/01-schema.sql:
members и training_registrations со всеми первоначальными столбцами и связью member_id.
Числовые ID не переименовываются и не заменяются.

V2 добавляет UUID обоим объектам. Для REST UUID — публичный идентификатор.
У training_registrations дополнительно появляются code (у существующих строк FIT-<id>),
personal, archived, updated_at и version. У members добавляется version.
Создаются пользователи, роли, refresh-сессии, теги, заметки, аудит и preview импорта.
V3 добавляет версию авторизации в refresh-сессии и ограничения непустых предметных полей.

Hibernate запускается с ddl-auto=validate. Создание и изменение схемы выполняет Flyway.
V4 добавляет отдельную роль CLIENT, связь учетной записи с клиентом,
тарифы, заказы и купленные абонементы. Подробности — в [PAYMENTS.md](PAYMENTS.md).

Миграции не удаляют исходные данные. На новой базе применяются V1/V2/V3/V4.
На копии существующей КР №1 можно установить baseline=1 и применить V2/V3.

## ER-схема

```mermaid
erDiagram
    members ||--o{ training_registrations : member_id
    training_registrations ||--o{ booking_tags : uuid
    training_registrations ||--o{ booking_notes : uuid
    user_accounts ||--o{ booking_notes : author_id
    user_accounts ||--o{ refresh_sessions : user_id
    user_accounts ||--o{ user_roles : user_id
    roles ||--o{ user_roles : role
    user_accounts ||--o{ import_previews : owner_id
    members {
        bigint id PK
        uuid uuid UK
        varchar full_name
        varchar phone UK
        varchar email UK
        varchar membership_type
        boolean active
        bigint version
    }
    training_registrations {
        bigint id PK
        uuid uuid UK
        varchar code UK
        bigint member_id FK
        varchar training_name
        varchar trainer_name
        date training_date
        time start_time
        int duration_minutes
        varchar status
        varchar category
        boolean personal
        boolean archived
        timestamp created_at
        timestamp updated_at
        bigint version
    }
    audit_events {
        uuid id PK
        varchar actor
        varchar event_type
        varchar entity_type
        uuid entity_id
        timestamptz occurred_at
        varchar description
        varchar correlation_id
    }
```

AuditEvent хранит email действовавшего пользователя как снимок, а не обязательный FK:
события не теряются при переименовании аккаунта, и возможен аудит неуспешного входа
по ещё не существующему логину. entity_id также сохраняется после окончательного удаления.

FK и UNIQUE поддерживают связи и уникальность. CHECK задают допустимые статусы,
типы абонемента, диапазон длительности, непустые поля. Индексы созданы по клиенту,
статусу/архиву, дате, длительности, personal, lower(training_name), lower(trainer_name),
тегам, заметкам, refresh, preview и полям аудита.

## Запуск с существующей копией КР №1

Рабочая sportclub на localhost:5432 не изменяется скриптом start-compose.ps1:
Docker использует собственный volume и порт 55432. Для переноса используйте копию базы.

1. Сделайте резервную копию своей sportclub штатными средствами PostgreSQL.
2. Восстановите её в отдельную базу для КР №3, сохранив таблицы и sequence.
   Для обычного dump/restore используйте совместимую версию PostgreSQL:
   резервная копия PostgreSQL 18 не гарантирует восстановление на PostgreSQL 17.
3. Укажите URL этой копии в корневом .env:
   SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/sportclub_kr3
   и правильные POSTGRES_USER/POSTGRES_PASSWORD.
4. Установите SPRING_PROFILES_ACTIVE=default, чтобы не добавлять демонстрационные строки.
5. Если копия содержит только исходную схему КР №1 без flyway_schema_history,
   перед первым запуском временно задайте в PowerShell:
   `$env:SPRING_FLYWAY_BASELINE_ON_MIGRATE='true'`
   и `$env:SPRING_FLYWAY_BASELINE_VERSION='1'`.
   Это допустимо только после сверки схемы копии с V1.
6. Запустите backend/run-local.ps1. Flyway зарегистрирует baseline=1 и применит V2/V3.
7. После успешного запуска удалите временные переменные окружения baseline.
   Далее schema history управляется автоматически.

Для Docker с уже восстановленной исходной схемой можно на один первый запуск добавить
SPRING_FLYWAY_BASELINE_ON_MIGRATE=true и SPRING_FLYWAY_BASELINE_VERSION=1
в environment сервиса backend. Это параметры перехода конкретной существующей копии,
они намеренно не включены по умолчанию.

## Перенос данных между PostgreSQL 18 и Docker PostgreSQL 17

Для этой пары вместо межверсионного полного dump можно перенести только исходные
таблицы через CSV. На новом Docker-volume сначала выключите профиль demo и запустите
миграции. В таблицах members/training_registrations не должно быть данных.

Через psql, подключённый к исходной базе, экспортируйте:

```text
\copy members(id,full_name,phone,email,membership_type,active) TO 'members.csv' WITH (FORMAT CSV, HEADER, ENCODING 'UTF8')
\copy training_registrations(id,member_id,training_name,trainer_name,training_date,start_time,duration_minutes,status,category,created_at) TO 'training_registrations.csv' WITH (FORMAT CSV, HEADER, ENCODING 'UTF8')
```

В psql, подключённом к новой базе, импортируйте в одной транзакции:

```text
BEGIN;
\copy members(id,full_name,phone,email,membership_type,active) FROM 'members.csv' WITH (FORMAT CSV, HEADER, ENCODING 'UTF8')
\copy training_registrations(id,member_id,training_name,trainer_name,training_date,start_time,duration_minutes,status,category,created_at) FROM 'training_registrations.csv' WITH (FORMAT CSV, HEADER, ENCODING 'UTF8')
UPDATE training_registrations SET code='FIT-' || id, updated_at=created_at;
SELECT setval(pg_get_serial_sequence('members','id'),COALESCE(MAX(id),1),MAX(id) IS NOT NULL) FROM members;
SELECT setval(pg_get_serial_sequence('training_registrations','id'),COALESCE(MAX(id),1),MAX(id) IS NOT NULL) FROM training_registrations;
COMMIT;
```

UUID и новые признаки получат значения DEFAULT; исходные ID и member_id сохранятся.
Сравните количество строк и несколько связей с исходной базой. Если любая команда
импорта завершилась ошибкой, выполните ROLLBACK и исправьте причину.
Не сохраняйте выгруженные контакты и пароли в Git.

## Что проверяет PostgresMigrationTest

Тест создаёт две собственные временные схемы внутри специально указанной тестовой базы.
Первая проходит миграции с пустой схемы. Во второй сначала создаётся V1 без Flyway,
добавляются клиент id=42 и запись id=77, затем выполняется baseline=1 и V2/V3.
Проверяются сохранённые ID, member_id, новые UUID, code=FIT-77, роли и история миграций.
Временные тестовые схемы удаляются в finally. Рабочая public-схема не изменяется.
