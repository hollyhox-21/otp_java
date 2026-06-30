# OTP Protection Service

Backend-сервис защиты операций одноразовыми кодами (OTP). Пользователь инициирует
операцию, сервис генерирует уникальный код с ограниченным временем жизни, рассылает его
по выбранному каналу (SMS / Email / Telegram / файл) и затем проверяет введённый код.

Проект написан на **чистом JDK + JDBC** без веб-фреймворков: HTTP-слой реализован на
`com.sun.net.httpserver`, доступ к данным — на JDBC (PostgreSQL 17), аутентификация — на JWT.

## Архитектура (три слоя)

Полная схема — в [architecture.svg](architecture.svg) (клиенты → API → сервисы → DAO → PostgreSQL,
а также каналы рассылки, внешние эмуляторы, фоновый планировщик и обозначение защиты доступа
по JWT/роли). Для вставки в отчёт рядом лежит растровая версия [architecture.png](architecture.png).

```
HTTP (com.sun.net.httpserver)        ←  org.example.http.*
   │  AuthHandler / AdminHandler / OtpHandler
   ▼
Сервисный слой (бизнес-логика)        ←  org.example.service.*
   │  AuthService, AdminService, OtpService, JwtService,
   │  PasswordEncoder, OtpExpiryScheduler, notification.*
   ▼
DAO (JDBC)                           ←  org.example.dao.*
   │  UserDao, OtpConfigDao, OtpCodeDao
   ▼
PostgreSQL 17
```

### Таблицы БД (создаются автоматически при старте)

| Таблица      | Назначение                                                                 |
|--------------|----------------------------------------------------------------------------|
| `users`      | логин, хеш пароля (PBKDF2), роль (`ADMIN` / `USER`)                          |
| `otp_config` | единственная строка конфигурации (PK зафиксирован `id = 1`, больше одной строки быть не может) |
| `otp_codes`  | коды со статусом `ACTIVE` / `EXPIRED` / `USED`, привязкой к `operation_id` и сроком жизни |

## Запуск

### 1. Поднять инфраструктуру (PostgreSQL + эмуляторы)

```bash
docker compose up -d
```

| Сервис     | Адрес                         | Назначение                          |
|------------|-------------------------------|-------------------------------------|
| PostgreSQL | `localhost:5432` (otp/otp)    | база данных                         |
| GreenMail  | SMTP `localhost:3025`, API `http://localhost:8081` | эмулятор Email |
| SMPPSim    | SMPP `localhost:2775`, web `http://localhost:8088` | эмулятор SMS  |

### 2. Собрать и запустить приложение

```bash
mvn clean package          # собирает target/otp-service.jar (fat jar)
java -jar target/otp-service.jar
# либо без сборки jar:
mvn exec:java
```

Сервис поднимется на `http://localhost:8080`. Проверка: `curl localhost:8080/health`.

Конфигурация — в `src/main/resources/application.properties` (порт, БД, JWT, дефолты OTP,
интервал планировщика просрочки).

## API

Аутентификация — заголовок `Authorization: Bearer <token>`. Токен выдаётся при логине.

### Публичные эндпоинты

| Метод | Путь                  | Тело                                         | Ответ |
|-------|-----------------------|----------------------------------------------|-------|
| POST  | `/api/auth/register`  | `{"login","password","role":"USER\|ADMIN"}` | 201 `{id,login,role}` |
| POST  | `/api/auth/login`     | `{"login","password"}`                       | 200 `{token}` |

> Второй администратор зарегистрироваться не может — `409 Conflict`.

### Администратор (`role = ADMIN`)

| Метод  | Путь                       | Тело / параметры                      | Описание |
|--------|----------------------------|---------------------------------------|----------|
| GET    | `/api/admin/otp-config`    | —                                     | текущая конфигурация |
| PUT    | `/api/admin/otp-config`    | `{"codeLength":6,"ttlSeconds":300}`   | изменить длину кода и TTL |
| GET    | `/api/admin/users`         | —                                     | список пользователей (без админов) |
| DELETE | `/api/admin/users/{id}`    | —                                     | удалить пользователя и его OTP-коды (каскад) |

### Пользователь (любой аутентифицированный)

| Метод | Путь                  | Тело                                                            | Описание |
|-------|-----------------------|-----------------------------------------------------------------|----------|
| POST  | `/api/otp/generate`   | `{"operationId","channel":"SMS\|EMAIL\|TELEGRAM\|FILE","recipient"}` | сгенерировать и разослать код |
| POST  | `/api/otp/validate`   | `{"operationId","code"}`                                        | проверить код |

Код **не возвращается** в ответе на `generate` (как у реального OTP) — он доставляется по
каналу. При `channel=FILE` (и при сбое любого канала) код пишется в `otp-codes.txt` в корне
проекта.

Пример сценария:

```bash
B=http://localhost:8080
# регистрация + логин
curl -s -X POST $B/api/auth/register -d '{"login":"alice","password":"alice123"}'
TOK=$(curl -s -X POST $B/api/auth/login -d '{"login":"alice","password":"alice123"}' | jq -r .token)
# генерация (в файл)
curl -s -X POST -H "Authorization: Bearer $TOK" $B/api/otp/generate \
     -d '{"operationId":"op-1","channel":"FILE"}'
CODE=$(grep op-1 otp-codes.txt | sed -E 's/.*code=([0-9]+).*/\1/')
# валидация
curl -s -X POST -H "Authorization: Bearer $TOK" $B/api/otp/validate \
     -d "{\"operationId\":\"op-1\",\"code\":\"$CODE\"}"   # -> {"status":"VALID"}
```

## Каналы рассылки

| Канал      | Реализация                              | Конфиг |
|------------|-----------------------------------------|--------|
| `EMAIL`    | Jakarta Mail (Angus Mail) по SMTP       | `email.properties` (по умолчанию → GreenMail) |
| `SMS`      | jsmpp по протоколу SMPP                  | `sms.properties` (по умолчанию → SMPPSim) |
| `TELEGRAM` | Telegram Bot API (`sendMessage`)         | `telegram.properties` (по умолчанию выключен — нужен токен бота) |
| `FILE`     | запись в `otp-codes.txt` в корне проекта | всегда доступен; используется как fallback |

Если основной канал недоступен (эмулятор не запущен, Telegram не настроен), код
**гарантированно** записывается в файл, а сбой логируется — код не теряется.

### Настройка Telegram

Канал реализован полностью (Telegram Bot API, `sendMessage`). Чтобы он заработал:

1. Создать бота через [@BotFather](https://t.me/BotFather), получить токен.
2. Прописать токен в `src/main/resources/telegram.properties` → `telegram.botToken=...`.
3. Получатель должен один раз написать боту (бот не может писать первым); затем
   его `chat_id` берётся из `https://api.telegram.org/bot<token>/getUpdates`.
4. Этот `chat_id` передаётся как `recipient` при генерации кода.

> Токен — секрет: в репозитории `telegram.botToken` оставлен пустым. Пока он не задан,
> канал отключён и код уходит в файл (`fallback`).

## Админ-панель (React)

В каталоге [`frontend/`](frontend) — веб-интерфейс администратора на React + Vite + TypeScript
(вход, конфигурация OTP, список и удаление пользователей).

```bash
cd frontend && npm install && npm run dev   # http://localhost:5173
```

Vite проксирует `/api` на бэкенд (`:8080`), поэтому CORS не требуется. Подробности —
в [frontend/README.md](frontend/README.md).

## Просрочка кодов

Фоновый планировщик (`OtpExpiryScheduler`, `ScheduledExecutorService`) каждые
`otp.expiry.intervalSeconds` (по умолчанию 30 с) переводит все просроченные `ACTIVE`-коды
в статус `EXPIRED`. Дополнительно при валидации просроченный код определяется немедленно.

## Логирование

SLF4J + Logback (`src/main/resources/logback.xml`): вывод в консоль и в `logs/otp-service.log`
(ротация по дням).
