# Проверка КР №3

## Повторяемые команды

```powershell
mvn -f backend/pom.xml test
mvn -f backend/pom.xml package
node --check backend/src/main/resources/static/app.js
mvn test
```

Backend-тесты работают на H2. Контекст действительно загружается, запросы MockMvc
проходят настоящую цепочку Spring Security и сервисы с JPA, а не подменённые контроллеры.
Для PostgreSQL-теста укажите параметры отдельной проверочной базы:

```powershell
$env:KR3_TEST_JDBC_URL='jdbc:postgresql://localhost:55432/fitness_kr3_test'
$env:KR3_TEST_DB_USER='your_test_user'
$env:KR3_TEST_DB_PASSWORD='your_test_password'
mvn -f backend/pom.xml test
```

Базу fitness_kr3_test нужно предварительно создать; пользователь должен иметь право
создавать временные схемы. При отсутствии переменных PostgresMigrationTest пропускается.
Код теста создаёт и удаляет только свои схемы с префиксом kr3_test_.

## Проверка web-клиента в браузере

Сценарий backend/scripts/browser-check.cjs использует Playwright и проверяет
работающий backend через реальные страницы и формы. Применяйте его к отдельной
демонстрационной базе: сценарий добавляет клиентов, записи, пользователя,
меняет пароль тестового администратора и выполняет CSV/архивные операции.

```powershell
npm install --prefix .verification --no-save playwright
$env:NODE_PATH=(Resolve-Path .verification/node_modules).Path
$env:E2E_BASE_URL='http://localhost:8093'
$env:E2E_ADMIN_EMAIL='admin@example.org'
$env:E2E_ADMIN_PASSWORD='your_disposable_admin_password'
$env:E2E_NEW_PASSWORD='BrowserPermanent1!Test'
$env:E2E_ALLOW_WRITES='true'
$env:E2E_BROWSER_CHANNEL='msedge'
node backend/scripts/browser-check.cjs
```

Для Chromium без установленного Edge сначала установите браузер Playwright
через `node .verification/node_modules/playwright/cli.js install chromium`
и не задавайте E2E_BROWSER_CHANNEL.

Сценарий проверяет вход и обязательную смену, справочник, создание/редактирование
тренировки, поиск, нагрузку, заметки, CSV preview/apply/export, массовый статус,
архив/восстановление, refresh после reload, отсутствие токенов в browser storage,
HttpOnly/Strict cookie, аналитику, пользователей, VIEWER, аудит, мобильный viewport,
выход и отсутствие JavaScript/CSP-ошибок. Скриншоты и JSON-результат сохраняются
в .verification/screenshots (этот каталог исключён из Git).

## Зафиксированные результаты

Проверка выполнена 11 ноября 2026 года, Windows, Java 21.0.12, Maven 3.9.11.

После добавления покупок, 12 ноября 2026 года: **28 успешных тестов, 0 ошибок**
при включённой проверке PostgreSQL (15 исходных API, 3 модульных, 6 клиентских,
3 контрактных теста ЮKassa, 1 миграционный). Без переменных PostgreSQL
выполняются 27 тестов и пропускается один миграционный.

- RulesTest: границы нагрузки, политика паролей и лимит UTF-8 для BCrypt,
  буквальные LIKE-символы, защита экспортируемых CSV-ячеек от формул.
- ApiIntegrationTest: загрузка контекста/health/OpenAPI, DTO-валидация, коды ошибок,
  CRUD/version/архив/восстановление/удаление, поиск/фильтры/сортировка/страницы,
  роли и временный пароль, refresh/rotation/logout, заметки, массовые операции,
  CSV NEW_ONLY/UPSERT, администрация, блокировка входов, отзыв токенов после сброса,
  отключённый справочник, временные правила тренировок, ошибки/владелец/срок CSV.
- PostgresMigrationTest: пустая PostgreSQL и переход существующей КР №1 через baseline
  с сохранением исходных строк, ID и внешнего ключа.
- ClientCommerceTest: регистрация CLIENT, изоляция от сотрудников и чужих заказов,
  цена на сервере, декодируемый QR, одна выдача при конкурентных проверках,
  продление, снимок условий, отмена и повтор после сетевого сбоя.
- YooKassaGatewayTest: контракт реального HTTP API, Basic Auth/Idempotence-Key,
  отклонение боевого ключа, неверного test, суммы, metadata и постороннего домена.
- Миграция V4 применена к работающей Docker-базе; пароли пользователей сохранены.
- Backend отдельно запущен на изолированной PostgreSQL 18; миграции V1–V3 и
  Hibernate validate выполнены, health=UP. Рабочая sportclub не менялась.
- Browser-check: полный сценарий прошёл в headless Microsoft Edge, desktop 1440×1000
  и mobile 390×844; JavaScript и CSP-ошибок не обнаружено.
- Swagger UI отдельно проверен в Edge: отображаются 29 операций, ошибок CSP нет.
- Docker: образ собран из исходников, PostgreSQL 17 и backend имеют статус healthy;
  smoke-проверка на localhost:8080 прошла для health, OpenAPI, 401, correlation ID,
  login/me, запрета работы с временным паролем, refresh-ротации и logout.
- Проверка сохранности Docker: обычные down и up не изменили ни число записей,
  ни набор UUID тренировок; после повторного запуска оба сервиса healthy.
  В flyway_schema_history успешно зарегистрированы V1, V2 и V3.
- Миграционный тест дополнительно прошёл на PostgreSQL 17.11 из Docker, включая
  baseline существующей схемы КР №1; временные тестовые схемы удалены.
- Пользовательская команда backend/start-compose.ps1 выполнена успешно повторно:
  существующий .env сохранён, сборка взята из кэша, оба сервиса healthy.
- Исходный JavaFX: 23 теста прошли; один JdbcIntegrationTest по умолчанию пропущен
  без специального разрешения на интеграционную проверку рабочей БД.
  Исправлена несовместимая модель Booking: long ID, название, категория и длительность
  вместо устаревшего поля цены.

Отчёты JUnit: backend/target/surefire-reports и target/surefire-reports.
Локальные технические логи: .verification. Секреты и токены не включаются в отчёт для сдачи.

Повторить smoke без установки пакетов (нужен Node.js):

```powershell
node backend/scripts/smoke.cjs
```

По умолчанию он использует начальные реквизиты из .env и не меняет предметные данные.
Если пароль уже сменён, передайте текущий через переменную SMOKE_PASSWORD.

## Подтверждение email в веб-регистрации — 3 декабря 2026

`mvn -f backend/pom.xml -q test`: 34 теста успешно, 1 проверка миграций PostgreSQL пропущена без отдельной тестовой БД. Добавлены 6 проверок жизненного цикла кода и API-проверка запрета регистрации без кода, с неверным кодом, для другого email и при повторном использовании. Коммерческие тесты теперь регистрируют клиента через отправку письма с подменённым SMTP, а не обходят проверку. JavaScript проверен `node --check`.

После пересборки Docker backend и PostgreSQL healthy. Реальный POST /api/auth/register/send-code вернул 200: SMTP принял письмо для указанного пользователем адреса; проверка содержимого почтового ящика пользователем не выполнялась. На работающем сайте доступна обновлённая форма с отправкой кода.
