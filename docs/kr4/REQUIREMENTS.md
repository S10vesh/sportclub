# КР №4 — соответствие требованиям

Тема сохранена: спортклуб, записи на тренировки. Веб и Android работают с одним backend КР №3 и общей базой. Код PostgreSQL/JDBC в Android отсутствует.

| Требование | Реализация |
|---|---|
| Java, Android native | `android-client`, source/target 17, AppCompat/Material Activity, XML shell, Java native forms |
| Вход, понятные ошибки, NATIVE | `LoginActivity`, `LoginRequest.clientType`, `ApiErrorUtil` |
| Смена временного пароля | `LoginActivity.forcePassword`, обязательный барьер перед главным меню |
| Восстановление сессии | Login → public refresh → `SessionManager.apply` |
| Access только в памяти | `SessionManager.accessToken`, не сериализуется в настройки |
| Зашифрованный refresh | `EncryptedTokenStore`, AES-256/GCM, Android Keystore, SharedPreferences ciphertext |
| Меню по ролям, профиль, выход | `MainActivity`, `CurrentUser.isAdmin/canEdit/isClient` |
| Аналитика, все 8 показателей | `DashboardActivity`, `Analytics` total/active/archived/personal/averageDuration/byMember/byStatus/byLoadLevel |
| RecyclerView, поиск, фильтры, страницы, swipe | `BookingsActivity`, `Rows`, серверный `/bookings` |
| Карточка, статус/справочник/число/флаг/теги/вычисляемое поле | `BookingDetailActivity`, нагрузка NORMAL/INTENSE/HIGH получена от сервера |
| Создание/редактирование, version | `BookingForms`, обязательные поля, ISO дата/время, справочник с API, duration 30–240 |
| Архив/восстановление/окончательное удаление | `BookingDetailActivity`, подтверждения, version; сервер дополнительно проверяет роли и архив |
| Справочник | `MembersActivity`, просмотр всем сотрудникам, изменения ADMIN |
| Заметки с автором/датой/закреплением | `BookingDetailActivity`, методы notes в Retrofit, проверка автора/ADMIN |
| 5 массовых операций, успехи/ошибки | `BookingsActivity.bulk`, максимум 200 выбранных UUID, `BulkResult` |
| Импорт CSV, системный picker, multipart | OpenDocument → фоновое чтение до 2 МБ → `/import/preview` |
| Предварительная проверка и подтверждение | CsvPreview validRows/errorRows/errors → подтверждение → JSON previewId в `/import/apply` |
| Экспорт CSV | CreateDocument, фоновая загрузка и запись через ContentResolver |
| Пользователи ADMIN | `AdminActivity`: создание/изменение ролей/active/сброс временного пароля, CLIENT + memberId |
| Аудит ADMIN | `AdminActivity`, поиск q и серверные страницы |
| Retrofit/Gson/OkHttp | `FitnessApi`, `ApiProvider` |
| Bearer и correlation ID | `AuthInterceptor`; public interceptor также задаёт correlation ID |
| Refresh при 401, максимум один повтор, синхронизация | `RefreshAuthenticator`, session.refreshLock и responseCount |
| Ошибка refresh возвращает на login | очистка session, финальный 401 обрабатывается `ClubActivity` |
| Сеть не в UI-потоке | Retrofit enqueue; Authenticator в потоке OkHttp; CSV/bitmap — отдельный executor |
| Секреты не в логах | HTTP logging interceptor отсутствует, тестовые секреты не зашиты в исходники |
| HTTPS release / локальный debug HTTP | Main/debug manifests + network_security_config + проверка base URL |
| Минимум 3 unit-теста | ClubRulesTest (4) + ApiContractTest (4), дополнительно DeviceSmokeTest (3) на реальном эмуляторе |
| APK и запуск на эмуляторе | Команды и результаты в VERIFICATION.md |

Дополнительно перенесены веб-регистрация с кодом на почту, CLIENT-кабинет, каталог тарифов, покупки, QR тестовой ЮKassa и продажи ADMIN. Секреты платёжной системы в Android не передаются.

Учёт фактического списания посещений и банковский СБП не реализованы и в исходной КР №3: QR — ссылка на тестовую страницу оплаты, лимит посещений — условие тарифа.
