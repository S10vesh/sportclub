# КР №3. Запись на тренировки

Самостоятельный Maven-модуль: Spring Boot 3.5.5, Java 21, PostgreSQL 17, Spring Data JPA,
Flyway, Spring Security, JWT, Swagger. Интерфейс HTML/CSS/JavaScript обслуживается самим
backend: отдельные Node.js, npm и frontend-сервер для работы приложения не требуются.

## Запуск

Для новой функции покупки: [регистрация клиента и подключение тестового магазина ЮKassa](../docs/kr3/PAYMENTS.md).
Клиент использует отдельную роль CLIENT, тарифы, собственные заказы/абонементы и QR-ссылку на внешнюю оплату.

В корне репозитория, при работающем Docker Desktop:

```powershell
powershell -ExecutionPolicy Bypass -File .\backend\start-compose.ps1
```

Первый запуск скачивает образы и Maven-зависимости; он может занять несколько минут.
Скрипт создаёт отсутствующий корневой `.env` со случайными секретами, собирает образ и
дожидается обоих healthcheck. Существующий `.env` не перезаписывается.

| Назначение | Адрес |
|---|---|
| Web-интерфейс | http://localhost:8080/ |
| API | http://localhost:8080/api |
| Swagger | http://localhost:8080/swagger-ui.html |
| OpenAPI | http://localhost:8080/v3/api-docs |
| Health | http://localhost:8080/actuator/health |
| PostgreSQL | jdbc:postgresql://localhost:55432/sportclub |

Логин и временный пароль первого администратора: `BOOTSTRAP_ADMIN_EMAIL` и
`BOOTSTRAP_ADMIN_PASSWORD` в корневом `.env`. При первом входе обязательна смена пароля.
После смены требуется повторный вход. Bootstrap создаёт администратора только в пустой
таблице пользователей: изменение `.env` не сбрасывает существующий пароль.

Профиль `demo` добавляет 5 клиентов и 10 записей только при полностью пустых таблицах
клиентов и тренировок. Даты демонстрации отсчитываются от московской даты запуска.
Для своей базы задайте `SPRING_PROFILES_ACTIVE=default`.

Прямой запуск и обслуживание:

```powershell
docker compose --env-file .env -f backend/docker-compose.yml up -d --build --wait
docker compose --env-file .env -f backend/docker-compose.yml ps
docker compose --env-file .env -f backend/docker-compose.yml logs --tail 100 backend
docker compose --env-file .env -f backend/docker-compose.yml down
```

Обычный `down` сохраняет базу в именованном volume `fitness-booking-kr3_fitness_kr3_data`.
Порты публикуются только на `127.0.0.1`. Для другого порта измените `APP_PORT` и
`CORS_ALLOWED_ORIGINS` согласованно. Локальная PostgreSQL КР №2 на порту 5432 продолжает
работать отдельно.

## Работа с интерфейсом

1. Войдите и смените временный пароль.
2. В разделе «Клиенты» создайте клиента или используйте демонстрационного.
3. В «Записях на тренировки» создайте запись: код, клиент, тренировка, тренер,
   дата/время, длительность, статус, категория, персональный формат, теги.
4. Проверьте поиск, фильтры, сортировку и размер страницы. В карточке доступны
   UUID, версия, время создания/изменения и история заметок.
5. Выберите записи флажками для массовой операции. Ошибки отдельных UUID
   выводятся отдельно от успешных результатов.
6. Архивная запись доступна через фильтр «Архив». Оттуда доступны восстановление
   и окончательное удаление администратором.
7. Экспорт CSV учитывает применённые фильтры и сортировку. Импорт сначала проверяется.
8. «Аналитика» показывает сводку, «Пользователи» — роли и пароли, «Журнал аудита» —
   историю действий и correlation ID.

## Права и пароли

| Действие | VIEWER | EDITOR | ADMIN |
|---|---|---|---|
| Записи, карточки, заметки, клиенты, аналитика, экспорт | Да | Да | Да |
| Создать/изменить запись, архив, восстановление, импорт, массовые операции | — | Да | Да |
| Добавить заметку | — | Да | Да |
| Изменить/удалить заметку | — | Свои | Все |
| Изменить справочник клиентов | — | — | Да |
| Окончательно удалить архивную запись | — | — | Да |
| Пользователи и аудит | — | — | Да |

Пользователь может иметь несколько ролей. Проверки выполняются на сервере.
Окончательное удаление дополнительно управляется `PERMANENT_DELETE_ENABLED`
(скрипт для учебной демонстрации устанавливает `true`).

Пароль: не менее 12 символов, не более 72 байт UTF-8, строчная и прописная
латинские буквы, цифра, спецсимвол. При создании/сбросе администратор задаёт временный
пароль; кнопка генерации использует браузерный `crypto.getRandomValues`.
API принимает пароль на входе и никогда не возвращает его или BCrypt-хеш.
После смены/сброса пароля и изменения прав все прежние токены становятся недействительны.
Пять неудачных попыток блокируют учетную запись на 15 минут; дополнительно ограничен
поток попыток с одного IP.

Access JWT действует 15 минут; refresh — 14 дней. Refresh хранится в БД только как SHA-256-хеш,
каждый refresh заменяет токен и отзывает прежний. Браузер использует HttpOnly,
SameSite=Strict cookie и держит access только в памяти. При HTTPS включите `COOKIE_SECURE=true`.
Android-клиент может использовать `refreshToken` из ответа и передавать его JSON-телом.
Выход отзывает refresh-сессию; уже выданный access ограничен своим коротким сроком жизни.

## REST API

Названия `bookings` и `members` соответствуют тренировкам и клиентам исходного проекта.
Полные схемы запросов и ответов доступны в Swagger. Для защищённых вызовов:
`Authorization: Bearer <accessToken>`.

| Метод | Путь | Назначение |
|---|---|---|
| POST | /api/auth/login | Email и пароль |
| POST | /api/auth/refresh | JSON refreshToken или HttpOnly cookie |
| POST | /api/auth/logout | Отзыв refresh-сессии |
| GET | /api/auth/me | Текущий пользователь |
| POST | /api/auth/password | currentPassword и newPassword |
| GET / POST | /api/bookings | Список / создание |
| GET / PUT / DELETE | /api/bookings/{id} | Карточка / изменение / архив |
| POST | /api/bookings/{id}/restore | Восстановление, тело {version} |
| DELETE | /api/bookings/{id}/permanent | Окончательное удаление |
| POST | /api/bookings/bulk | Массовая операция |
| POST | /api/bookings/import/preview | Multipart file и query mode |
| POST | /api/bookings/import/apply | {previewId} |
| GET | /api/bookings/export | CSV по текущему фильтру |
| GET / POST | /api/bookings/{id}/notes | История / создание заметки |
| PUT / DELETE | /api/bookings/{id}/notes/{noteId} | Изменение / удаление |
| GET / POST | /api/members | Справочник / создание клиента |
| PUT | /api/members/{id} | Изменение, включение/отключение клиента |
| GET | /api/analytics/summary | Аналитическая сводка |
| GET / POST | /api/admin/users | Список / создание пользователя |
| PUT | /api/admin/users/{id} | Имя, email, роли, активность |
| POST | /api/admin/users/{id}/reset-password | temporaryPassword |
| GET | /api/admin/audit | Поиск, сортировка, пагинация |

Для PUT передавайте `version` из карточки. Для DELETE — `?version=...`.
Конфликт с уже изменённой записью возвращает 409.

Пример создания:

```json
{
  "code": "FIT-1001",
  "memberId": "замените-на-UUID-клиента",
  "trainingName": "Йога",
  "trainerName": "Мария Соколова",
  "trainingDate": "2099-12-15",
  "startTime": "10:00",
  "durationMinutes": 60,
  "status": "PLANNED",
  "category": "YOGA",
  "personal": false,
  "tags": ["утро", "начинающие"]
}
```

Параметры списка и экспорта: `q`, `memberId`, `status`, `personal`,
`loadLevel`, `tag`, `archived` (по умолчанию false),
`duration` с `durationOp=EQ|NE|LT|LTE|GT|GTE`, `minDuration`, `maxDuration`.
Пагинация: `page=0`, `size=20`, максимум 100.
Сортировка: `sort=trainingDate,asc`, также code, trainingName, trainerName,
durationMinutes, status, createdAt, updatedAt. Для равных значений добавляется
сортировка по UUID, чтобы страницы оставались стабильными.
Поиск буквальный, регистр не учитывается; SQL-параметры и LIKE-символы экранируются.

Время тренировок — местное московское, время аудита/создания — UTC.
Длительность 30–240 минут. Нагрузка: до 60 — NORMAL, 61–90 — INTENSE,
свыше 90 — HIGH. Новую плановую тренировку нельзя назначить в прошлое;
будущую нельзя завершить; завершённый статус нельзя поменять на другой.

JSON-ошибка содержит `timestamp,status,message,path,correlationId,fields`.
Коды: 400 — данные, 401 — вход, 403 — права, 404 — отсутствующий объект,
409 — версия/целостность, 429 — превышение числа попыток.
Клиент не получает stack trace. `X-Correlation-ID` принимается в безопасном формате
или генерируется; тот же ID попадает в аудит и ответ.

## CSV

UTF-8, допускается BOM; разделитель запятая; стандартные CSV-кавычки для значений
с запятыми. Заголовки в этом порядке:

```text
code,memberId,trainingName,trainerName,trainingDate,startTime,durationMinutes,status,category,personal,tags
```

UUID клиента берётся из справочника; `personal` — строго `true` или `false`;
теги разделяются `|` (сам тег не может содержать этот символ или перевод строки).
До 20 тегов по 40 символов. Названия категорий свободные до 40 символов.

Режимы: `NEW_ONLY` — существующий код считается ошибкой; `UPSERT` — создание или
обновление по коду. Дубли кодов в одном файле — ошибка. Предварительная проверка
возвращает количество корректных/ошибочных строк и сообщения с номерами записей.
Максимум 2 МБ, 2000 записей. Preview привязан к пользователю и хранится в БД 30 минут;
apply принимает только его UUID, перепроверяет файл с учётом текущего состояния базы
и допускает однократное применение. При ошибке весь импорт откатывается.
Архивные записи перед UPSERT нужно восстановить.

Экспорт ограничен 10000 строками; при превышении нужно сузить фильтр.
Текстовые ячейки, которые могут интерпретироваться Excel как формула,
получают защитный апостроф. Служебные UUID/версии и история заметок в CSV не переносятся;
код служит внешним идентификатором, memberId сохраняет связь с клиентом.

## Структура и проверка

- `controller` — REST и проверки ролей.
- `service` — бизнес-правила, DTO-маппинг, транзакции, CSV, аудит.
- `repository` — Spring Data JPA, параметризованные запросы и блокировки.
- `domain` — сущности и enum.
- `dto` — входные/выходные record, Bean Validation; секреты скрыты в toString.
- `security` — JWT, пароль, текущий пользователь, ограничения входа.
- `filter` — JPA Specifications, допустимые сортировки, correlation ID.
- `error` — единый формат ошибок.
- `config` — Security, OpenAPI, bootstrap, демонстрационные данные.
- `src/main/resources/db/migration` — SQL Flyway, ddl-auto=validate.
- `src/main/resources/static` — полный web-клиент.

```powershell
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package
node --check backend/src/main/resources/static/app.js
```

Обычные тесты используют H2. Проверка реальных миграций включается переменными
`KR3_TEST_JDBC_URL`, `KR3_TEST_DB_USER`, `KR3_TEST_DB_PASSWORD` и использует собственные
временные схемы внутри указанной проверочной PostgreSQL-базы.
[Подробности проверки](../docs/kr3/VERIFICATION.md).

Для backend против локальной отдельной базы: настройте `SPRING_DATASOURCE_URL`
в `.env`, затем `powershell -ExecutionPolicy Bypass -File backend/run-local.ps1`.
[Порядок переноса КР №1](../docs/kr3/DATABASE.md).
