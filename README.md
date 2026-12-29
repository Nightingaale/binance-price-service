<h1 align="center">Binance Price Service</h1>

<p align="center">
  История средней цены торговой пары на Binance Spot
</p>

<p align="center">
  <a href="build.gradle"><img alt="Java 17" src="https://img.shields.io/badge/Java-17-E76F00?style=flat-square"></a>
  <a href="build.gradle"><img alt="Spring Boot 3.5.16" src="https://img.shields.io/badge/Spring_Boot-3.5.16-548C31?style=flat-square&amp;logo=springboot&amp;logoColor=white"></a>
  <a href="docker-compose.yaml"><img alt="PostgreSQL 16" src="https://img.shields.io/badge/PostgreSQL-16-336791?style=flat-square&amp;logo=postgresql&amp;logoColor=white"></a>
  <a href="gradle/wrapper/gradle-wrapper.properties"><img alt="Gradle 8.14.4" src="https://img.shields.io/badge/Gradle-8.14.4-176B75?style=flat-square&amp;logo=gradle&amp;logoColor=white"></a>
</p>

<p align="center">
  <a href="#быстрый-старт">Быстрый старт</a> ·
  <a href="#как-это-работает">Архитектура</a> ·
  <a href="#запросы-и-ответы">Запросы</a> ·
  <a href="#настройки">Настройки</a> ·
  <a href="#сбои-и-восстановление">Сбои</a> ·
  <a href="#тесты">Тесты</a> ·
  <a href="postman/binance-price-service.postman_collection.json">Postman</a>
</p>

Сервис на Spring Boot собирает среднюю цену одной торговой пары Binance Spot и сохраняет историю в PostgreSQL. По сохранённым данным можно получить последнюю цену, среднее за период и направление изменения цены.

В [стандартной конфигурации](.env.example) сервис отслеживает `BNBUSDT` с паузой 30 секунд между опросами. Запросы клиентов читают данные из базы и не расходуют лимит запросов к Binance.

## Быстрый старт

Для запуска нужны Docker с Compose и доступ к `api.binance.com`. Ключ Binance не требуется.

### Подготовка окружения

В корне проекта нужно создать `.env` из шаблона.

```sh
cp -n .env.example .env
```

Команда сохраняет существующий `.env`. Для новой базы нужно задать `POSTGRES_PASSWORD`.

По умолчанию [Compose](docker-compose.yaml) публикует оба порта на всех интерфейсах. Для доступа только с этого компьютера в `.env` можно указать `APP_PORT=127.0.0.1:8080` и `POSTGRES_PORT=127.0.0.1:5432`.

### Запуск приложения и PostgreSQL

```sh
docker compose up --build
```

[Dockerfile](Dockerfile) собирает приложение из исходников с помощью Gradle Wrapper. Устанавливать Java и Gradle на хосте или заранее собирать архив не нужно.

После проверки готовности PostgreSQL Compose запускает приложение. Liquibase применяет [миграции](src/main/resources/db/changelog/db.changelog-master.yaml).

### Проверка после запуска

В [коллекции Postman](postman/binance-price-service.postman_collection.json) есть четыре запроса цен. По умолчанию `{{baseUrl}}` равен `http://localhost:8080`.

**Доступность PostgreSQL**

```http
GET {{baseUrl}}/api/v1/health
```

Ответ `{"status":"UP"}` подтверждает подключение к базе. Проверка доступна отдельно от коллекции Postman.

**Последняя сохранённая цена**

```http
GET {{baseUrl}}/api/v1/prices/latest
```

До первого успешного опроса и записи в базу сервис возвращает `404`.

```json
{
  "symbol": "BNBUSDT",
  "price": "600.20",
  "fetchedAt": "2026-09-01T10:00:30Z"
}
```

`fetchedAt` показывает, когда сервис получил ответ Binance. Время указано по всемирному координированному времени (UTC) с точностью до секунды. Поле `price` содержит строку для сохранения десятичной точности.

<details>
<summary><strong>Запуск в фоне, логи и остановка</strong></summary>

Для запуска в фоне используется `docker compose up --build -d`.

```sh
docker compose logs -f app
```

`Ctrl+C` завершает просмотр логов. При запуске без `-d` в окне `docker compose up` эта комбинация останавливает сервисы.

Остановка и удаление контейнеров с сохранением истории в томе `postgres_data`

```sh
docker compose down
```

</details>

<details>
<summary><strong>Запуск без Compose со своим PostgreSQL</strong></summary>

Для запуска через Gradle нужны комплект разработки Java 17 и PostgreSQL. У роли должны быть права на создание схемы и таблиц, а также на чтение и запись данных.

При таком запуске Spring Boot не читает `.env` автоматически. В окружении процесса нужны `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, все `BINANCE_*` и `DB_HEALTH_VALIDATION_TIMEOUT_SECONDS` из [шаблона](.env.example).

По умолчанию [application.yaml](src/main/resources/application.yaml) задаёт адрес `localhost:5432`. Для другой базы нужно указать `SPRING_DATASOURCE_URL`, например `jdbc:postgresql://db.internal:5432/binance-service`. Параметры подключения можно переопределить через `SPRING_DATASOURCE_USERNAME` и `SPRING_DATASOURCE_PASSWORD`, а порт приложения через `SERVER_PORT`.

```sh
./gradlew bootRun
```

</details>

## Как это работает

**Binance Spot** → Планировщик → **PostgreSQL** → `PriceService` → Клиент

[PricePollingScheduler](src/main/java/com/example/binancepriceservice/scheduler/PricePollingScheduler.java) через [BinanceClient](src/main/java/com/example/binancepriceservice/client/binance/BinanceClient.java) запрашивает `GET /api/v3/avgPrice?symbol=BNBUSDT`. Пауза между опросами (`fixedDelay`) начинается после завершения предыдущего цикла, включая запись в базу.

[PriceSnapshotRepository](src/main/java/com/example/binancepriceservice/repository/PriceSnapshotRepository.java) сохраняет каждый снимок в таблице `"binance-service".price_snapshots`. В запись входят торговая пара, цена, время получения ответа и идентификатор опроса `poll_id`.

[PriceService](src/main/java/com/example/binancepriceservice/service/PriceService.java) возвращает данные только для пары из `BINANCE_SYMBOL`. После смены пары история предыдущей остаётся в базе.

## Запросы и ответы

Маршруты определены в [PriceController](src/main/java/com/example/binancepriceservice/controller/PriceController.java) и [HealthController](src/main/java/com/example/binancepriceservice/controller/HealthController.java).

| Метод и путь | Параметры | Результат |
| --- | --- | --- |
| `GET /api/v1/prices/latest` | Нет | Последний сохранённый снимок |
| `GET /api/v1/prices` | `from`, `to`, `page`, `size` | Страница истории, новые записи первыми |
| `GET /api/v1/prices/average` | `from`, `to` | Среднее арифметическое цен |
| `GET /api/v1/prices/trend` | `from`, `to` | Сравнение первой и последней цен |
| `GET /api/v1/health` | Нет | Состояние подключения к PostgreSQL |

По умолчанию коллекция Postman охватывает всю историю. Для выборки за период обязательны `from` и `to` в формате ISO 8601 с часовым поясом. Обе границы входят в выборку.

В примере за одну минуту сохранены две цены, `600.00` и `600.20`.

| Параметр | Значение в примере |
| --- | --- |
| `from` | `2026-09-01T10:00:00Z` |
| `to` | `2026-09-01T10:01:00Z` |
| `page` | `0` |
| `size` | `1` |

### История

```http
GET {{baseUrl}}/api/v1/prices?from={{from}}&to={{to}}&page={{page}}&size={{size}}
```

```json
{
  "items": [
    { "symbol": "BNBUSDT", "price": "600.20", "fetchedAt": "2026-09-01T10:00:30Z" }
  ],
  "page": 0,
  "size": 1,
  "totalElements": 2,
  "hasNext": true
}
```

По умолчанию `page=0` и `size=20`. Сначала идут новые снимки. При совпадении времени первой идёт запись с большим `id`. Поле `hasNext` показывает, есть ли следующая страница.

### Средняя цена

```http
GET {{baseUrl}}/api/v1/prices/average?from={{from}}&to={{to}}
```

```json
{ "averagePrice": 600.10 }
```

Каждый снимок содержит среднюю цену, рассчитанную Binance. За выбранный период сервис вычисляет среднее арифметическое снимков. В примере `(600.00 + 600.20) / 2 = 600.10`.

PostgreSQL вычисляет `AVG(price)` с типом `NUMERIC`. В Java результат хранится в `BigDecimal`, в ответе `averagePrice` передаётся числом.

### Тренд

```http
GET {{baseUrl}}/api/v1/prices/trend?from={{from}}&to={{to}}
```

```json
{
  "symbol": "BNBUSDT",
  "start_date": "2026-09-01",
  "end_date": "2026-09-01",
  "trend": "UPWARD"
}
```

Тренд зависит от первой и последней цены за период. При росте сервис возвращает `UPWARD`, при снижении `DOWNWARD`, при равных ценах `FLAT`. Для расчёта нужны минимум два снимка.

Поля `start_date` и `end_date` содержат даты из `from` и `to` в UTC.

### Пустые выборки и ошибки

| Код ответа | Когда возвращается |
| --- | --- |
| `200 OK` с `items: []` | На запрошенной странице истории нет записей |
| `400 Bad Request` | Пропущен обязательный параметр, неверно задано время, `from > to`, `page < 0` или `size < 1` |
| `404 Not Found` | Ещё нет последней цены или нет снимков для расчёта среднего за период |
| `422 Unprocessable Entity` | Для расчёта тренда найдено меньше двух снимков |
| `503 Service Unavailable` | Проверка `/api/v1/health` не смогла подтвердить доступность базы. В ответе будет `code: DATABASE_UNAVAILABLE` |

## Настройки

Шаблон настроек находится в [.env.example](.env.example). После изменения `.env` нужно повторно выполнить `docker compose up --build`.

| Переменная | Пример | Назначение |
| --- | --- | --- |
| `BINANCE_SYMBOL` | `BNBUSDT` | Торговая пара для сбора и чтения |
| `BINANCE_POLL_INTERVAL` | `PT30S` | Пауза между опросами, 30 секунд |
| `BINANCE_CONNECT_TIMEOUT` / `BINANCE_READ_TIMEOUT` | `PT5S` / `PT15S` | Срок ожидания подключения и ответа Binance |
| `BINANCE_TOO_MANY_REQUESTS_CODE` / `BINANCE_IP_BANNED_STATUS` | `-1003` / `418` | Код превышения лимита и статус блокировки |
| `BINANCE_RATE_LIMIT_FALLBACK` / `BINANCE_BAN_FALLBACK` | `PT1M` / `PT2M` | Паузы в одну и две минуты, если нет корректного `Retry-After` |
| `DB_HEALTH_VALIDATION_TIMEOUT_SECONDS` | `2` | Время проверки соединения с базой в секундах |
| `POSTGRES_DB` / `POSTGRES_USER` | `binance-service` / `postgres` | Имя базы и роль при инициализации пустого тома |
| `POSTGRES_PASSWORD` | Задаётся локально | Пароль роли при создании базы. Изменение `.env` не меняет пароль в существующей базе |
| `APP_PORT` / `POSTGRES_PORT` | `8080` / `5432` | Порты приложения и PostgreSQL на хосте |

## Сбои и восстановление

### Ошибка при запросе к Binance

При ошибке запроса сервис пропускает запись. Если Binance ограничивает частоту запросов, `BinanceClient` учитывает `Retry-After` в секундах. Без корректного заголовка действуют паузы из `.env`. По умолчанию клиент ждёт одну минуту при `429` и `403` и две минуты при `418`.

### Ошибка при записи в PostgreSQL

При ошибке записи планировщик оставляет снимок в `pendingSnapshot`. В следующем цикле он повторяет вставку с исходными `poll_id` и `fetched_at`. Сбор новых цен продолжается после успешной записи.

Ограничение `ON CONFLICT (poll_id) DO NOTHING` предотвращает дубли при повторной вставке. Одинаковые цены разных опросов сохраняются отдельно.

Несохранённый снимок хранится в памяти и теряется при перезапуске приложения.

<details>
<summary><strong>Вариант доработки с Apache Kafka</strong></summary>

Kafka в текущую реализацию не входит. Очередь сообщений позволила бы продолжать опрос Binance во время простоя PostgreSQL.

1. Планировщик отправляет `pollId`, `symbol`, `price` и `fetchedAt` в топик `price-snapshots` и ждёт подтверждения Kafka. При повторной отправке идентификатор и время остаются прежними.
2. Отдельный обработчик читает сообщение и вызывает `PriceSnapshotRepository.insertIfAbsent()`. Позицию чтения (offset) он фиксирует в Kafka только после успешного завершения транзакции в PostgreSQL.
3. Если база недоступна, обработчик повторяет вставку с паузой. После перезапуска он продолжает с последней зафиксированной позиции. От повторной записи защищает тот же уникальный `poll_id`.

После перезапуска можно будет восстановить снимки, которые Kafka уже подтвердила. Для этого срок хранения сообщений должен покрывать простой базы и время обработки накопившихся снимков.

</details>

### Хранение истории

У каждого экземпляра свой планировщик и свои `poll_id`. Две реплики с одной парой будут независимо записывать цены. Автоматической очистки истории нет. Срок хранения и резервное копирование настраиваются отдельно.

## Тесты

```sh
./gradlew test
```

Для полного набора тестов нужен Docker. [PriceFlowIntegrationTest](src/test/java/com/example/binancepriceservice/integration/PriceFlowIntegrationTest.java) запускает PostgreSQL через Testcontainers и подменяет Binance локальным сервером.

Интеграционные тесты проверяют четыре запроса цен, возобновление опроса после ошибки биржи и защиту от повторной вставки одного снимка.

Остальные тесты можно запустить без Docker.

```sh
./gradlew test --tests '*BinanceClientTest' --tests '*PricePollingSchedulerTest' \
  --tests '*PriceServiceTest' --tests '*HealthControllerTest'
```
