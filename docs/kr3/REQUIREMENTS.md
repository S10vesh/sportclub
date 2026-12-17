# Сверка КР №3 с заданием

Предметная область: запись клиентов фитнес-клуба на тренировки.
Основная сущность — Booking / training_registrations; справочник — Member / members.
Исходное JavaFX-приложение остаётся в корневом Maven-проекте. Backend — отдельный модуль.

| Требование | Реализация | Как проверить |
|---|---|---|
| Spring Boot REST, Java 21, PostgreSQL | backend/pom.xml, FitnessApplication, application.yml | Сборка; Swagger; health |
| Отдельный frontend | static/index.html, app.js, styles.css | Открыть /; доступны все сценарии |
| Пакеты controller/service/repository/domain/dto/security/filter/error/config | backend/src/main/java/ru/mirea/fitness | Просмотр структуры |
| Связь с КР №1; новые поля миграциями | V1 — исходная схема; V2/V3 — расширения | PostgresMigrationTest, DATABASE.md |
| Docker обязателен; два отдельных сервиса | Dockerfile и docker-compose.yml | docker compose ps |
| Корневой .env и .env.example | init-env.ps1 создаёт случайные секреты | Запуск start-compose.ps1 |
| Только localhost; healthcheck обоих сервисов; постоянный volume | docker-compose.yml | ps; down/up сохраняет данные |
| Логин/пароль; текущий пользователь | AuthController /login, /me | Вход и карточка пользователя |
| Три уровня доступа | VIEWER, EDITOR, ADMIN; SecurityConfig, @PreAuthorize | ApiIntegrationTest, отдельный viewer в браузере |
| Короткий access JWT | JwtTokens: подпись, issuer, срок, версия авторизации | 15 минут; неверный JWT → 401 |
| Refresh с серверной сессией | refresh_sessions; хеш SHA-256; ротация | Новый refresh работает, прежний → 401 |
| Выход с отзывом refresh | /auth/logout | Повторный refresh → 401 |
| Смена пароля, обязательный временный | /auth/password; JwtFilter | Другие API запрещены до смены |
| BCrypt; пароли не хранятся/не возвращаются открыто | Passwords, PasswordEncoder, явные UserView | Нет пароля/хеша в ответах; поле password_hash в БД |
| Защита от неудачных входов | 5 попыток / 15 минут в БД + IP limiter | Тест блокировки |
| UUID и отдельный внешний код | Booking.id → uuid, Booking.code unique | Карточка; повторный код → 409 |
| Текстовые поля и справочник | Название, тренер, категория, Member | Форма создания |
| Статус и число | BookingStatus; durationMinutes 30–240 | Валидация 400 |
| Логический признак | personal | Форма, фильтр, аналитика |
| Теги | booking_tags, до 20 тегов | Карточка; массовые операции; CSV |
| Вычисляемый показатель | LoadLevel: NORMAL/INTENSE/HIGH по длительности | RulesTest; изменение длительности |
| Создание/изменение, version, архив | createdAt, updatedAt, @Version, archived | Карточка; устаревшая версия → 409 |
| CRUD по UUID | /api/bookings и /{id} | Создать, открыть, изменить |
| Архив, восстановление | DELETE /{id}; POST /{id}/restore | Фильтр «Архив», кнопка «Вернуть» |
| Окончательное удаление — администратор | /{id}/permanent, @PreAuthorize ADMIN, флаг конфигурации | Архивная запись; EDITOR → 403 |
| Проверка version при изменении | checkVersion и @Version Hibernate | Два запроса с одной версией → второй 409 |
| Свободный поиск | По коду, клиенту, тренировке, тренеру, категории | q, без учёта регистра |
| Все обязательные фильтры | memberId,status,personal,loadLevel,tag,archived,duration | Форма фильтров и BookingFilter |
| Числовые операции сравнения | EQ,NE,LT,LTE,GT,GTE; min/max | Выбрать оператор в форме |
| ≥3 сортировок; серверная пагинация; предел страницы | Paging, 8 полей сортировки, максимум 100 | size=101 → 400 |
| Нет SQL/JPQL-конкатенации пользовательских строк | Criteria API; @Query с :параметрами; whitelist сортировок | Поиск с SQL-подобной строкой ничего не раскрывает |
| Справочник: список/создание/изменение/вкл/выкл, только ADMIN | /api/members, MemberService | Отключить клиента, история сохраняется |
| Заметки: история, CRUD, автор, время, закрепление | BookingNote, NoteService | Карточка; автор/ADMIN редактирует |
| Массовые операции с набором UUID | ARCHIVE,RESTORE,STATUS,ADD_TAG,REMOVE_TAG | Флажки; BulkResult.succeeded/errors |
| Независимый результат каждой массовой операции | Отдельная транзакция на UUID | Существующий+несуществующий UUID: 1 успех, 1 ошибка |
| CSV экспорт с текущим фильтром | /export, общий BookingFilter | Поиском выбрать запись и экспортировать |
| CSV preview/apply раздельно | /import/preview и /import/apply, import_previews | До apply запись не создаётся |
| Количество корректных/ошибочных строк | CsvPreview.validRows/errorRows/errors | Неверный UUID/дата/длительность |
| Два режима импорта | NEW_ONLY и UPSERT по code | NEW_ONLY отклоняет существующий код; UPSERT обновляет |
| Аналитика: общее/активные/архив/логический признак/среднее | Analytics, BookingService.analytics | /api/analytics/summary, раздел «Аналитика» |
| Группировка по справочнику/статусу/расчетному показателю | byMember,byStatus,byLoadLevel | Диаграммы и API |
| Пользователи с пагинацией, создание, имя/логин/роли/активность | /api/admin/users | Раздел «Пользователи» |
| Временный пароль при сбросе; отключенный не входит | /reset-password; active; authVersion | Тест отключения и сброса |
| Аудит входов и важных изменений | AuditService; audit_events | Поиск LOGIN/CREATE/UPDATE/CSV_IMPORT и др. |
| Поля аудита; correlation ID | actor,eventType,entityType,entityId,occurredAt,description,correlationId | Ответный X-Correlation-ID и событие в журнале |
| Аудит только ADMIN; поиск/сортировка/страницы | /api/admin/audit, AdminService | VIEWER → 403; форма журнала |
| Bean Validation, обязательность/длины/диапазоны/форматы | dto/Api.java, BookingQuery | Ошибки полей → 400 |
| Из контроллеров возвращаются DTO, не сущности | Api.*View, PageView | Сигнатуры контроллеров; OpenAPI |
| Единый JSON ошибок, без stack trace | Errors, ApiError; обработчики Spring Security | 400/401/403/404/409 |
| Flyway; ddl-auto=validate | application.yml, V1/V2/V3 | Запуск на PostgreSQL; flyway_schema_history |
| Все обязательные таблицы и связи | users,roles,user_roles,refresh,bookings,members,tags,notes,audit | DATABASE.md; SQL-миграции |
| Индексы и ограничения PostgreSQL | V1/V2/V3: FK, UNIQUE, CHECK, индексы | SQL; реальный миграционный тест |
| Swagger /swagger-ui.html | OpenApiConfig; springdoc 2.8.9 | Публичная схема; защищённые операции требуют JWT |
| Smoke Spring Context | ApiIntegrationTest | contextHealthAndOpenApi |
| Тест бизнес-правила/расчётного показателя | RulesTest | Границы 60/61/90/91 |
| Тест фильтра/поиска | ApiIntegrationTest | Все фильтры; буквальный %; SQL-подобная строка |
| Тест безопасности/политики паролей | RulesTest + ApiIntegrationTest | BCrypt-лимит, роли, блокировка, ротация, отзыв |

Все требуемые маршруты реализованы с предметными именами bookings и members.
Дополнительно реализован [кабинет CLIENT с покупкой абонемента и QR-оплатой через тестовый API ЮKassa](PAYMENTS.md).
Клиентская роль изолирована от трёх исходных ролей сотрудников; изменения БД находятся в V4.
Клиент Android КР №4 сможет использовать те же JSON DTO и Bearer JWT без изменения backend.
На защите потребуется самостоятельно объяснять код; [подготовка](DEFENSE.md) включает
сценарий демонстрации, транзакции, миграции и вопросы.
