# bot-fiz · Мониторинг сервера в Telegram

![Java 17](https://img.shields.io/badge/Java-17-2364aa) ![Maven](https://img.shields.io/badge/build-Maven-a12545) ![JUnit 5](https://img.shields.io/badge/tests-JUnit_5-26834a)

Бот показывает нагрузку сервера, проверяет TCP-порты и системные службы. При превышении порога CPU, RAM или диска он отправляет уведомление администраторам из `ADMIN_IDS`.

[Запуск](#start) · [Команды](#commands) · [Архитектура](#architecture) · [Задачи](#tasks) · [Тесты](#tests)

<a id="start"></a>
## 🚀 Быстрый старт

### Вариант 1. Запуск через Docker Compose

В контейнере показатели и доступные службы могут отличаться от хоста. Не запускайте две копии с одним токеном.

Требуется установленный **Docker** и **Docker Compose**.

1. Клонируйте репозиторий и создайте файл `.env` на основе шаблона:
   ```bash
   git clone https://github.com/GoodyYam/bot-fiz.git
   cd bot-fiz
   cp .env.example .env
   ```
2. Укажите в `.env` свой токен от [@BotFather](https://t.me/BotFather) и Telegram ID администраторов через запятую:
   ```env
   BOT_TOKEN=ваш_токен
   ADMIN_IDS=123456789,987654321
   ```
3. Соберите и запустите контейнер в фоне:
   ```bash
   docker compose up -d --build
   ```
   Просмотр логов и остановка:
   ```bash
   docker compose logs -f
   docker compose down
   ```

### Вариант 2. Сборка и запуск автономного `fat-JAR` (JDK 17+)

1. Соберите проект (прогонятся тесты и создастся `target/bot-fiz.jar`):
   ```bash
   mvn clean package
   ```
   *(В IntelliJ IDEA можно запустить фазу **Lifecycle → package** на панели Maven).*

2. Задайте переменные окружения и запустите JAR:
* **Linux / macOS:**
  ```bash
  export BOT_TOKEN="ваш_токен"
  export ADMIN_IDS="ваш_telegram_id"
  java -jar target/bot-fiz.jar
  ```
* **Windows (PowerShell):**
  ```powershell
  $env:BOT_TOKEN="ваш_токен"
  $env:ADMIN_IDS="ваш_telegram_id"
  java -jar target/bot-fiz.jar
  ```

---


<a id="commands"></a>
## ⚡ Доступные команды

| Команда | Аргументы | Доступ | Описание |
| :--- | :---: | :---: | :--- |
| `/help` | `[имя_команды]` | Публичный | Список всех команд или детальная справка по указанной команде |
| `/about` | — | Публичный | Информация о назначении, возможностях и концепции бота |
| `/author` | — | Публичный | Сведения о разработчиках проекта |
| `/ram` | — | Админ | Статистика использования физической памяти (ОЗУ) и раздела подкачки (Swap) |
| `/cpu` | — | Админ | Количество потоков, общая загрузка CPU, нагрузка процесса бота и Load Average |
| `/uptime` | — | Админ | Время непрерывной работы процесса бота (JVM) и операционной системы сервера |
| `/status` | — | Админ | Сводный дашборд состояния сервера (CPU, RAM, Swap, Disk, Uptime) с прогресс-барами |
| `/check` | `<host> <port>` | Админ | Проверка доступности TCP-порта на хосте и замер времени отклика (RTT) |
| `/service` | `<name>` | Админ | Проверка службы из белого списка |
| `/alerts` | — | Админ | Показать текущие настройки |
| `/alerts` | `on` или `off` | Админ | Включить или отключить мониторинг |
| `/alerts` | `cpu <1-100>`, `ram <1-100>`, `disk <1-100>` | Админ | Задать порог в процентах |
| `/alerts` | `cooldown <сек>` | Админ | Задать паузу между повторными уведомлениями |

Например, `/alerts cpu 90` задаёт порог CPU в 90 %, а `/alerts cooldown 300` задаёт паузу в пять минут.

<a id="architecture"></a>
## Архитектура

Исходники находятся в [src/main/java/org/example](src/main/java/org/example).

| Компонент | Ответственность |
| --- | --- |
| `Main`, `TelegramBot` | Запуск приложения и обмен сообщениями через Telegram Long Polling |
| `CommandHandler`, `AdminAuthService` | Разбор команд и проверка прав |
| `command/` | Реализации интерфейса `Command`, включая `AlertsCommand` |
| `service/` | Сбор метрик, проверка портов и служб |
| `AlertScheduler`, `AlertNotifier` | Фоновая проверка порогов и отправка уведомлений |
| `service/model/` | Настройки `AlertConfig`, тип метрики `AlertMetricType` и снимок показателей `ResourceSnapshot` |

<a id="tasks"></a>
## Декомпозиция проекта

### Этап 1. Базовый каркас и транспортный слой (Выполнено)
- [x] **Задача 1.1. Архитектурное ядро и CLI-режим** — `Command`, `CommandHandler`, `/about`, `/author`, `/help`, `CommandHandlerTest`.
- [x] **Задача 1.2. Интеграция с Telegram Bots API (Long Polling)** — `TelegramBot`, чтение `BOT_TOKEN` из переменных окружения.

### Этап 2. Локальный мониторинг ресурсов сервера (Выполнено)
- [x] **Задача 2.1. Мониторинг оперативной памяти (`/ram`)** — `SystemMetricsService`, `RamMetrics`, `RamCommand`, `RamCommandTest`.
- [x] **Задача 2.2. Мониторинг нагрузки процессора и аптайма (`/cpu`, `/uptime`)** — `CpuMonitorService`, `CpuCommand`, `UptimeCommand` и тесты.
- [x] **Задача 2.3. Мониторинг дискового пространства** — анализ файловых хранилищ на базе `java.nio.file.FileStore`.
- [x] **Задача 2.4. Сводный дашборд состояния (`/status`)** — `StatusCommand` с прогресс-барами и `StatusCommandTest`.

### Этап 3. Безопасность, контроль доступа и развёртывание (Выполнено)
- [x] **Задача 3.1. Авторизация по White-листу (`Admin Filter`)** — `AdminAuthService`, проверка `userId` по переменной `ADMIN_IDS`, разделение на публичные и приватные команды, `AdminAuthServiceTest`.
- [x] **Задача 3.2. Сборка fat-JAR и Docker-образ** — настройка `maven-shade-plugin` в `pom.xml`, многоступенчатый `Dockerfile` (`maven:3.9.9-eclipse-temurin-17` → `eclipse-temurin:17-jre-alpine`), `.dockerignore`, `docker-compose.yml` и `.env.example`.

### Этап 4. Автоматический мониторинг и система уведомлений (Выполнено)
- [x] **Задача 4.1. Фоновый планировщик пороговых значений (`AlertScheduler`)**
    - Планировщик проверяет CPU, RAM и диск. Команда `/alerts` позволяет менять пороги и интервал между повторными уведомлениями.

### Этап 5. Мониторинг процессов, служб и сети (Выполнено)
- [x] **Задача 5.1. Сетевой чекер доступности портов и хостов (`/check <host> <port>`)** — `NetworkCheckService`, `CheckResult`, `CheckCommand` и unit-тесты.
- [x] **Задача 5.2. Безопасный контроль системных служб (`/service <name>`)** — `ServiceCheckService`, `ServiceStatusResult`, `ServiceCommand` с белым списком и защитой от *Command Injection*.


### Этап 6. Доработка системы алертов и командные подписки (Запланировано)

- [ ] **Задача 6.1.** Добавить уведомления о возникновении и устранении проблемы. Доработать cooldown, чтобы частые колебания показателей около порога не вызывали спам.
- [ ] **Задача 6.2.** Реализовать командные подписки на алерты с хранением в БД, приглашением участников по UUID-ссылкам и выбором получаемых уведомлений через inline-кнопки.

<a id="tests"></a>
## Тестирование

[Тесты JUnit 5](src/test/java/org/example) проверяют команды, авторизацию, сбор метрик, доступность портов, проверку служб и работу планировщика алертов.

```bash
mvn clean verify
```

После сборки откройте отчёт о покрытии тестами в `target/site/jacoco/index.html`. Готовый JAR находится в `target/bot-fiz.jar`.
