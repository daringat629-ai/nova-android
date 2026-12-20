# FinWise — личные финансы и финансовая грамотность

Android-приложение на Kotlin + Jetpack Compose (Material 3), Room, DataStore, MVVM, Navigation Compose, WorkManager.
Работает полностью офлайн, без регистрации. Язык по умолчанию — русский.

## Как получить APK
**Вариант 1 — GitHub (без компьютера):** загрузите проект в репозиторий GitHub (ветка `main`).
Workflow `.github/workflows/build.yml` сам запустит тесты, соберёт `app-release.apk` и выложит его в Releases → `latest` → `FinWise.apk`.

**Вариант 2 — Android Studio:** откройте папку проекта → дождитесь синхронизации Gradle →
`Build → Build APK(s)` или в терминале `gradle assembleRelease`.
APK: `app/build/outputs/apk/release/app-release.apk`. Тесты: `gradle testDebugUnitTest`.

## Установка на телефон
1. Скачайте `FinWise.apk` на телефон.
2. Откройте файл → разрешите «Установка из неизвестных источников» для браузера/файлового менеджера.
3. Нажмите «Установить». Release подписан debug-ключом — для личного использования этого достаточно; для Google Play нужен свой ключ.

## Архитектура
```
com.finwise.app
├── database/     Room: сущности, DAO, конвертер BigDecimal
├── data/         Repository (FinanceRepository, SettingsRepository/DataStore), CSV, резервные копии JSON
├── domain/       FinanceCalculator (все расчёты на BigDecimal), RecurringScheduler
├── analytics/    Advisor (интерфейс) + RuleBasedAdvisor — локальный помощник; сюда же подключается AI API
├── presentation/ theme, components (графики на Canvas), viewmodel (StateFlow), screens
├── navigation/   NavHost + нижняя навигация
└── utils/        Money (формат/парсинг), даты, иконки, PIN-хэш, напоминания (WorkManager)
```
