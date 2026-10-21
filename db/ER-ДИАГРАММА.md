# Связь таблиц sportclub

```mermaid
erDiagram
    members ||--o{ training_registrations : "записывается"
    members {
        bigint id PK
        varchar full_name
        varchar phone UK
        varchar email UK
        varchar membership_type
        boolean active
    }
    training_registrations {
        bigint id PK
        bigint member_id FK
        varchar training_name
        varchar trainer_name
        date training_date
        time start_time
        integer duration_minutes
        varchar status
        varchar category
        timestamp created_at
    }
```

Один клиент имеет от нуля до многих записей. Каждая запись относится ровно к одному клиенту: `training_registrations.member_id → members.id`.

Все столбцы обязательны (`NOT NULL`). Телефон и email уникальны. `ON DELETE RESTRICT` запрещает удалять клиента, у которого есть записи. Длительность — 30–240 минут. Статусы — `PLANNED`, `CONFIRMED`, `COMPLETED`, `CANCELLED`. Абонементы — `BASIC`, `PREMIUM`, `ANNUAL`.

Текстовая схема для просмотра без Mermaid:

```text
members                         training_registrations
--------------------            -----------------------
id (PK)             1 ------ N  member_id (FK, NOT NULL)
full_name                       id (PK)
phone (UNIQUE)                  training_name
email (UNIQUE)                  trainer_name
membership_type                 training_date, start_time
active                          duration_minutes, status
                                category, created_at
```
