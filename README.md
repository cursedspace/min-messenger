# MIN — учебный мессенджер

Десктопный мессенджер с клиент-серверной архитектурой и обменом сообщениями в реальном времени.
Проект выполнен на Java 25: JavaFX-клиент, Spring Boot REST/WebSocket-сервер,
PostgreSQL, Flyway, Hibernate, JPMS и Docker.

## Содержание

- [Возможности](#возможности)
- [Архитектура](#архитектура)
- [Технологии](#технологии)
- [Схема базы данных](#схема-базы-данных)
- [REST API](#rest-api)
- [WebSocket API](#websocket-api)
- [Запуск проекта](#запуск-проекта)
- [Переменные окружения](#переменные-окружения)
- [Тесты](#тесты)
- [Docker](#docker)
- [Развёртывание на Railway](#развёртывание-на-railway)
- [Матрица покрытия тем](#матрица-покрытия-тем)
- [Структура проекта](#структура-проекта)

## Возможности

### Аккаунт и профиль
- Регистрация и вход по логину и паролю.
- Пароли хранятся в виде PBKDF2-HMAC-SHA256 хеша со случайной солью.
- Профиль пользователя: имя, телефон, описание, аватар.
- Загрузка аватара с проверкой, что изображение квадратное; файлы сохраняются в `~/.min-messenger/avatars/`.
- Предпросмотр профиля и переход в форму редактирования.
- Настройка приватности «Не показывать мой статус активности».

### Чаты
- Создание личного чата по логину пользователя.
- Список чатов с последним сообщением, аватаром собеседника, бейджем непрочитанных сообщений и индикатором закрепа.
- Сортировка чатов: закреплённые сверху (по времени закрепа), затем по времени последнего сообщения.
- Закрепление чатов, не более 5 закреплённых чатов у пользователя.
- Скрытие чата для себя: чат возвращается при новом сообщении или повторном открытии.
- Удаление чата с подтверждением.
- Контекстное меню чата: закрепить/открепить, скрыть, удалить.

### Сообщения
- История сообщений с группировкой по датам.
- Отправка, редактирование и удаление собственных сообщений.
- Ограничение длины сообщения — 1000 символов, счётчик символов в поле ввода.
- Отметка «Ред.» для отредактированных сообщений.
- Статусы прочтения: `✓` и `✓✓`, счётчик непрочитанных сообщений в списке чатов.
- Автоматическая отметка прочитанным при открытом чате, активном окне и прокрутке внизу.
- Плавающий индикатор непрочитанных сообщений при прокрутке вверх; клик прокручивает чат вниз.
- Ответы на сообщения (поля `replyToId`, `replyToAuthor`, `replyToText` в модели и API).
- Плавная прокрутка списка чатов и ленты сообщений.
- Индикатор набора текста «печатает •◦◦» с TTL 4 секунды.
- Автоматическое обновление относительного времени статуса активности.

### Реальное время
- WebSocket-подключение клиента к серверу с автоматическим переподключением.
- Мгновенная доставка новых, изменённых и удалённых сообщений.
- Обновление списков чатов, статусов прочтения и индикатора набора текста без polling.
- Статус присутствия пользователя: «В сети», «Был(а) в сети …» или «Был(а) недавно» при скрытой активности.
- Приватность: при включённой настройке `hideActivity` сервер не раскрывает время последней активности офлайн-пользователя.

### Отчёты
- Отчёт по чату: количество сообщений и доля каждого участника (Stream API).
- Экспорт отчёта в CSV из контекстного меню чата.
- REST-эндпоинты `/report` и `/report.csv`.

### Интерфейс
- Тёмная тема с неоновым акцентом `#21d4ad`.
- FXML-разметка и внешняя CSS-таблица стилей.
- Анимации наведения и нажатия кнопок, свечение полей ввода, анимация появления пузыря сообщения.
- Кастомные неоновые скроллбары.
- Адаптивное поле ввода: `TextArea` с автовысотой 38–150 px, `Enter` — отправка, `Shift+Enter` — новая строка.

## Архитектура

Проект состоит из трёх Maven-модулей и использует JPMS (`module-info.java` в каждом модуле):

| Модуль | Назначение |
|---|---|
| `messenger-core` | Общие классы и учебные коллекции (`ArrayList`, `TreeSet`, `ArrayDeque`, `PriorityQueue`, `HashMap`). |
| `messenger-server` | Spring Boot-сервер: REST API, WebSocket, JPA/Hibernate, Flyway, работа с PostgreSQL. |
| `messenger-client` | JavaFX-клиент: окна входа/регистрации, чат, профиль, WebSocket-клиент, анимации. |

Схема взаимодействия:

```text
JavaFX-клиент (messenger-client)
   │  HTTP/REST (java.net.http)
   │  WebSocket /ws?userId=...
   ▼
Spring Boot-сервер (messenger-server)
   │  Spring Data JPA / Hibernate
   ▼
PostgreSQL 16 (Docker)
```

## Технологии

- Java 25 (`<release>25</release>`)
- JavaFX 25 (OpenJFX), FXML, CSS
- Spring Boot 3.5.16: Web, Data JPA, WebSocket, Actuator
- Hibernate 6 / Spring Data JPA
- PostgreSQL 16
- Flyway
- Maven 3.9+
- Docker, Docker Compose
- JUnit 5

## Схема базы данных

Миграции находятся в `messenger-server/src/main/resources/db/migration/`.

| Таблица | Назначение | Ключевые поля |
|---|---|---|
| `users` | Учётные записи | `id`, `login`, `password_hash`, `password_salt`, `created_at` |
| `profiles` | Профили пользователей | `user_id`, `name`, `phone`, `description`, `birth_date`, `avatar_path`, `last_active`, `is_online`, `hide_activity` |
| `chats` | Чаты | `id`, `title`, `is_group`, `created_at`, `last_message`, `avatar_path`, `last_message_at` |
| `chat_members` | Участники чатов и персональные настройки | `chat_id`, `user_id`, `hidden`, `pinned`, `pinned_at` |
| `messages` | Сообщения | `id`, `chat_id`, `sender_id`, `sender_name`, `text`, `sent_at`, `edited`, `is_read`, `reply_to_id`, `reply_to_author`, `reply_to_text` |

Миграции:
- `V1__init.sql` — базовая схема.
- `V3__message_replies.sql` — поля ответов на сообщения.
- `V4__message_edited.sql` — признак редактирования.
- `V5__message_read.sql` — признак прочтения.
- `V6__chat_pin_hide_sort.sql` — закрепление, скрытие и сортировка чатов.
- `V7__activity_privacy.sql` — настройка приватности активности.

## REST API

Базовый URL: `http://localhost:8080/api`.

### Аутентификация

| Метод | Путь | Описание |
|---|---|---|
| `POST` | `/auth/register` | Регистрация: `{login, password, name, phone}` |
| `POST` | `/auth/login` | Вход: `{login, password}` |

### Чаты

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/chats?userId={id}` | Список чатов пользователя |
| `POST` | `/chats` | Создание чата: `{title, groupChat}` |
| `POST` | `/chats/open` | Открыть/создать личный чат: `{userId, login}` |
| `DELETE` | `/chats/{chatId}?userId={id}` | Удалить чат |
| `POST` | `/chats/{chatId}/hide?userId={id}` | Скрыть чат у пользователя |
| `PUT` | `/chats/{chatId}/pin` | Закрепить/открепить: `{userId, pinned}` |
| `POST` | `/chats/{chatId}/read?userId={id}` | Отметить сообщения чата прочитанными |
| `GET` | `/chats/{chatId}/partner?userId={id}` | Данные собеседника и его активность |
| `POST` | `/chats/{chatId}/typing` | Индикатор набора: `{userId, typing}` |
| `GET` | `/chats/{chatId}/report` | Отчёт по сообщениям чата |
| `GET` | `/chats/{chatId}/report.csv` | Скачать отчёт CSV |

### Сообщения

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/chats/{chatId}/messages` | История сообщений |
| `POST` | `/chats/{chatId}/messages` | Отправить сообщение: `{senderId, senderName, text, replyToId}` |
| `PUT` | `/messages/{messageId}` | Редактировать сообщение: `{userId, text}` |
| `DELETE` | `/messages/{messageId}?userId={id}` | Удалить своё сообщение |

### Профиль

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/profile?userId={id}` | Получить профиль |
| `PUT` | `/profile` | Обновить профиль: `{userId, name, phone, description, avatarPath, hideActivity}` |

## WebSocket API

Подключение: `ws://localhost:8080/ws?userId={id}`.

Сервер отправляет JSON-события (сериализация через Jackson `ObjectMapper`):

| Тип события | Назначение |
|---|---|
| `message.created` | Новое сообщение в чате |
| `message.updated` | Сообщение отредактировано |
| `message.deleted` | Сообщение удалено |
| `messages.read` | Сообщения чата прочитаны |
| `chats.updated` | Обновлённый список чатов пользователя |
| `typing` | Пользователь печатает / перестал печатать |
| `presence` | Онлайн-статус и время последней активности пользователя |

При подключении сервер помечает пользователя онлайн, при закрытии последней сессии — офлайн.
При старте приложения устаревшие флаги `is_online` сбрасываются.

## Запуск проекта

### Требования

- JDK 25
- Maven 3.9+
- Docker Desktop (для PostgreSQL и/или всего сервера)

### Вариант 1. Сервер и база данных в Docker

Из корня проекта:

```bash
docker compose up -d --build
```

Проверить состояние:

```bash
docker compose ps
```

Оба контейнера (`min-messenger-db` и `min-messenger-server`) должны быть в статусе `healthy`.
Проверка health-эндпоинта:

```bash
curl http://localhost:8080/actuator/health
```

Ожидаемый ответ: `{"status":"UP"}`.

Логи сервера:

```bash
docker compose logs -f app
```

Остановить:

```bash
docker compose down
```

### Вариант 2. Сервер локально через Maven

1. Запустить только PostgreSQL:

```bash
docker compose up -d db
```

2. Собрать и запустить сервер:

```bash
mvn -B -pl messenger-core,messenger-server -am clean package
mvn -pl messenger-server spring-boot:run
```

Или запустить собранный JAR:

```bash
java -jar messenger-server/target/messenger-server-1.0.0.jar
```

Сервер будет доступен на `http://localhost:8080`.

### Запуск JavaFX-клиента

Сначала должен быть запущен сервер на `localhost:8080`.

Из корня проекта:

```bash
mvn -pl messenger-client javafx:run
```

После запуска:
1. Зарегистрируйте пользователя или войдите.
2. Нажмите «Добавить чат» и укажите логин другого пользователя.
3. Для проверки реального времени запустите второй экземпляр клиента под другим пользователем.

> Клиент обращается к `http://localhost:8080/api` и `ws://localhost:8080/ws`.
> Адреса заданы в `ApiClient.BASE_URL` и `RealtimeClient`.

### Полная сборка

```bash
mvn -B -pl messenger-core,messenger-server,messenger-client -am clean package
```

### Подключение к базе данных

```bash
docker exec -it min-messenger-db psql -U messenger -d messenger
```

## Переменные окружения

| Переменная | По умолчанию | Назначение |
|---|---|---|
| `PORT` | `8080` | Порт HTTP-сервера |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/messenger` | URL PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` | `messenger` | Пользователь БД |
| `SPRING_DATASOURCE_PASSWORD` | `secret` | Пароль БД |

В Docker Compose для сервера используется URL `jdbc:postgresql://db:5432/messenger`.

## Тесты

Запуск всех тестов:

```bash
mvn test
```

Сейчас тестами покрыт модуль `messenger-core`:
- `AppInfoTest` — проверка приветствия.
- `CollectionsTest` — проверка пяти учебных коллекций.

## Docker

- `Dockerfile` — multi-stage сборка: `maven:3.9-eclipse-temurin-25` для сборки и `eclipse-temurin:25-jre-alpine` для запуска.
- В образ копируется только серверный JAR.
- Настроен `HEALTHCHECK` на `/actuator/health`.
- `docker-compose.yml` поднимает PostgreSQL 16 и сервер, ожидая `service_healthy` для БД.
- Данные PostgreSQL хранятся в volume `min_messenger_pg`.

## Развёртывание на Railway

Серверная часть готова к деплою через Dockerfile:

1. Загрузите репозиторий на GitHub и подключите его в Railway.
2. Добавьте PostgreSQL-сервис Railway.
3. Задайте переменные окружения:
   - `SPRING_DATASOURCE_URL`
   - `SPRING_DATASOURCE_USERNAME`
   - `SPRING_DATASOURCE_PASSWORD`
   - `PORT` (Railway передаёт автоматически)
4. Healthcheck-путь: `/actuator/health/readiness`.
5. Сервер слушает порт из `PORT` (`server.port: ${PORT:8080}`), включён graceful shutdown.

Для проверки готовности БД используется `/actuator/health/readiness`, общий статус — `/actuator/health`.

## Матрица покрытия тем

| Требование / тема | Где реализовано |
|---|---|
| Java 25 | `pom.xml`: `<maven.compiler.release>25</maven.compiler.release>` |
| JavaFX 25, FXML, CSS | `messenger-client`: `ChatController`, `LoginController`, `RegisterController`, `fxml/*.fxml`, `css/min.css` |
| Spring Boot REST, DI, Actuator | `messenger-server`: контроллеры, сервисы, `application.yml` |
| Hibernate 6 / Spring Data JPA | `entity/*`, `repository/*`, `ddl-auto: validate` |
| PostgreSQL 16 | `docker-compose.yml`, `application.yml` |
| Flyway | `db/migration/V1__init.sql` … `V7__activity_privacy.sql` |
| Не менее 10 классов с разделением ответственности | контроллеры, сервисы, репозитории, сущности, DTO/record, клиентские контроллеры |
| 5 коллекций `java.util` | `messenger-core`: `MessageHistoryList` (`ArrayList`), `OnlineUsersSet` (`TreeSet`), `PendingMessagesQueue` (`ArrayDeque`), `PriorityChatQueue` (`PriorityQueue`), `UsersByLoginMap` (`HashMap`), покрыты `CollectionsTest` |
| Многопоточность / асинхронность | `CompletableFuture` в клиентских запросах, `ScheduledExecutorService` в `RealtimeClient`, `synchronized` и `ConcurrentHashMap` в `RealtimeWebSocketHandler`, `ConcurrentHashMap` в `TypingService` |
| Stream API | `MessageService.buildReport`: `stream`, `collect`, `groupingBy`, `counting`, `sorted`, `map`, `toList`; фильтрация и преобразование списков в `ChatService` и контроллерах |
| Собственное исключение | `MessageTooLongException` для сообщений длиннее 1000 символов |
| Рефлексия и пользовательская аннотация | `@NotBlank`, `ReflectionValidator` в `messenger-server/validation` |
| JPMS | `module-info.java` в `messenger-core`, `messenger-server`, `messenger-client` |
| Работа с файлами и экспорт отчётов | сохранение аватаров, экспорт CSV в `MessageService` и `ChatController` |
| Сериализация объектов | JSON-сериализация событий и сообщений через Jackson `ObjectMapper` в WebSocket-слое |
| WebSocket / реальное время | `WebSocketConfig`, `RealtimeWebSocketHandler`, `RealtimeService`, `RealtimeClient` |
| Docker / healthcheck | `Dockerfile`, `docker-compose.yml`, `/actuator/health` |
| Визуальная часть варианта 10 | пузыри сообщений, аватары, индикатор набора, плавная прокрутка, статусы активности, контекстные меню |

## Структура проекта

```text
min-messenger/
├── messenger-core/
│   └── src/main/java/com/messenger/core/
│       ├── AppInfo.java
│       └── collections/
├── messenger-server/
│   ├── src/main/java/com/messenger/server/
│   │   ├── controller/
│   │   ├── entity/
│   │   ├── exception/
│   │   ├── repository/
│   │   ├── service/
│   │   └── validation/
│   └── src/main/resources/
│       ├── application.yml
│       └── db/migration/
├── messenger-client/
│   ├── src/main/java/com/messenger/client/
│   └── src/main/resources/
│       ├── css/min.css
│       └── fxml/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
└── README.md
```
