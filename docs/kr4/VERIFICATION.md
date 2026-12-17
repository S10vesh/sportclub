# КР №4 — результаты проверки, 9 декабря 2026

## Сборка и статические проверки

На этом компьютере установлен Microsoft OpenJDK 17.0.21.1 в пользовательский каталог FitnessClub, без изменения глобальной Java backend. Настроены локальные SDK/JDK для Android Studio и официальный Gradle Wrapper 8.13; jar и дистрибутив проверены SHA-256.

Команда из корня:

```powershell
.\android-client\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest lintDebug --console=plain --max-workers=2
```

Результат: BUILD SUCCESSFUL. Java source/target 17, Gradle выполнялся на JDK 17. Debug APK собран и установлен в эмулятор. `lintDebug`: 0 errors, 25 warnings; предупреждения в основном рекомендуют более новые зависимости, target SDK и отмечают неиспользуемые ресурсы. Ошибки не подавлены baseline-файлом. AGP 8.13.2 из примера предупреждает о compileSdk 37.0 (официально проверен до 36.1); эта связка реально собрана и проверена на установленном эмуляторе API 37.0.

Unit-тесты: **8 успешно**, ошибок и пропусков нет:

- ClubRulesTest: правила пароля и UTF-8 лимит; длительность; теги; статусы и нагрузка.
- ApiContractTest: NATIVE login/DTO; archive/restore и version; apply CSV по previewId; серверная пагинация и роли.

## Реальный Android Emulator + backend КР №3

Устройство: Medium_Phone_API_37.0, backend http://10.0.2.2:8080/api/. PostgreSQL и backend работали в Docker.

DeviceSmokeTest: **3 успешно**, итог `OK (3 tests)`:

1. Вход через настоящий экран, переходы в аналитику/тренировки/клиентов/пользователей/аудит, наличие ciphertext вместо открытого refresh, восстановление с ротацией токена.
2. Через Retrofit создана тренировочная запись, открыта нативная карточка, изменена длительность и проверена нагрузка INTENSE; созданы/изменены/удалены заметки; массово добавлен тег; выполнен реальный CSV export → multipart preview → apply; архивирование и восстановление, удаление тестовой тренировки.
3. Создан временный CLIENT, проверено отсутствие меню сотрудников; через нативный каталог создан настоящий платёж тестового магазина ЮKassa, получен и отображён QR, выполнена проверка статуса и показан заказ в «Моих покупках». Реальная карта не использовалась, деньги не списывались; завершение карточной оплаты в этом Android-прогоне не выполнялось.

Отдельно принудительно остановлен процесс приложения через adb, затем запущен launcher: наблюдалось автоматическое восстановление главного меню по зашифрованному refresh без ввода пароля.

Один первоначальный запрос к внешней ЮKassa завершился сетевым таймаутом; подтверждена доступность провайдера, повторный прогон успешно получил QR. При такой ошибке приложение сохраняет заказ, сохраняет ключ попытки и предлагает повторить; тест допускает до трёх повторов с тем же ключом, не создавая новый платёж для одного заказа.

Espresso из примера 3.6.1 не поддерживал изменившийся InputManager Android 17. UI-тесты обновлены на stable Espresso 3.7.0, AndroidX Test Runner 1.7.0 и ext JUnit 1.3.0. [Официальные release notes](https://developer.android.com/jetpack/androidx/releases/test) описывают исправление вызова InputManager.

Временные тестовые аккаунты, клиенты, заказы, CSV previews и тренировочные записи удалены после проверок. Данные рабочих пользователей и пароли не изменялись. Аудит выполненных тестовых операций сохранён. Локальная тестовая сессия Android очищена, оставлен экран входа.

## Артефакты

- APK: `android-client/app/build/outputs/apk/debug/app-debug.apk`.
- Unit XML: `android-client/app/build/test-results/testDebugUnitTest/`.
- Lint: `android-client/app/build/reports/lint-results-debug.html`.
- Повторяемый запуск device-тестов: `android-client/scripts/verify-device.py`, с временными ADMIN-данными через ANDROID_TEST_EMAIL / ANDROID_TEST_PASSWORD. Для удаления тестовой тренировки на сервере требуется PERMANENT_DELETE_ENABLED=true. Сценарий CLIENT создаёт только тестовый платёж; тестовый магазин должен быть настроен.
- Скриншоты: [вход](screenshots/login.png), [QR оплаты](screenshots/payment-qr.png), [восстановленная сессия](screenshots/session-restored.png).

Backend и PostgreSQL после проверки healthy. Android-приложение и веб используют те же аккаунты.
