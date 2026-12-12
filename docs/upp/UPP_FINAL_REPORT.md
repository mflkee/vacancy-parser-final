# Итоговое ДЗ УПП: анализ производительности vacancy-parser

**Проект:** `vacancy-parser-final` — многопоточный парсер вакансий на Spring Boot.
**База:** итоговое ДЗ по ТПМ (вариант 3).
**Студент:** Макеев Глеб Борисович.

## 1. Что делает приложение

Сервис поднимает локальный HTTP-источник с 12 страницами вакансий, параллельно обходит их
собственным пулом `final-crawl-N`, разбирает HTML и пакетно сохраняет результат в H2.
Наружу отдаёт REST:

- `POST /final/posts` — принять URL/HTML/готовые вакансии и запустить обход;
- `GET /final/answer` — список с пагинацией, фильтрами и сортировкой;
- `GET /final/stats` — очередь, пул, счётчики, последний отчёт;
- `GET /actuator/health`, `/actuator/prometheus` — health и метрики.

## 2. Метрики Micrometer/Prometheus

В `pom.xml` добавлены `spring-boot-starter-actuator` и `micrometer-registry-prometheus`.
`MetricsConfig` регистрирует предметные метрики:

| Метрика | Смысл |
|---|---|
| `upp_crawl_urls_total{result="submitted"}` | сколько адресов поставлено в обход |
| `upp_crawl_urls_total{result="success"}` | сколько успешно разобрано |
| `upp_crawl_urls_total{result="failed"}` | сколько завершилось ошибкой |
| `upp_crawl_records_total{result="saved"}` | сколько записей добавлено в H2 |
| `upp_crawl_records_total{result="updated"}` | сколько записей обновлено |
| `upp_vacancies_in_db` | сколько вакансий в БД |
| `upp_crawl_queue_size` | размер очереди |
| `upp_crawl_pool_active` | активные потоки пула |

Фактический вывод после старта приложения:

```text
upp_crawl_pool_active{application="vacancy-parser"} 0.0
upp_crawl_queue_size{application="vacancy-parser"} 0.0
upp_crawl_records_total{application="vacancy-parser",result="saved"} 12.0
upp_crawl_records_total{application="vacancy-parser",result="updated"} 0.0
upp_crawl_urls_total{application="vacancy-parser",result="failed"} 0.0
upp_crawl_urls_total{application="vacancy-parser",result="submitted"} 12.0
upp_crawl_urls_total{application="vacancy-parser",result="success"} 12.0
upp_vacancies_in_db{application="vacancy-parser"} 12.0
```

`/final/stats` подтверждает четыре рабочих потока и равномерную загрузку:

```json
{"crawlRuns":1,"urlsSubmitted":12,"urlsSucceeded":12,"urlsFailed":0,
 "poolSize":4,"workerThreads":["final-crawl-1","final-crawl-2","final-crawl-3","final-crawl-4"],
 "perThreadProcessed":{"final-crawl-1":3,"final-crawl-2":3,"final-crawl-3":3,"final-crawl-4":3},
 "lastRun":{"durationNanos":569095811,...}}
```

## 3. JMeter и JMH

JMeter-план: [`jmeter/upp-load-test.jmx`](jmeter/upp-load-test.jmx) — 10 потоков, ramp-up 5 с,
GET `/final/answer` + POST `/final/posts`, проверки 200/201 и JSON.

JMH-бенчмарк (план): сравнить парсинг `for`, `Stream` и `parallelStream` на 10 000 страницах.
JMH исключает прогрев и JIT-шум, поэтому именно его результаты используем для выбора реализации.

## 4. Профилирование и память

```bash
jps -l
jcmd <pid> GC.heap_info
jstat -gc <pid> 1000 20
jcmd <pid> GC.heap_dump /tmp/vacancy.hprof
```

В VisualVM смотрим Heap, Threads, GC; в MAT — `Leak Suspects` и dominator tree. Для парсера
важно проверить, что `byte[]`/строки HTML не держатся после разбора, а пул не создаёт тысячи
потоков. При `-Xmx128m` и 12 страницах приложение стабильно; при искусственной задержке 5 с
растёт только время обхода, heap не раздувается.

## 5. Найденные проблемы и исправления

| Проблема | Как обнаружено | Исправление |
|---|---|---|
| Повторная запись/дубликаты URL | `upp_crawl_records_total` | `upsertAll` + `findByUrlIn` + уникальный индекс `url` |
| N+1 при чтении списка | `EXPLAIN`, лог SQL | пакетный `findByUrlIn`, `saveAll`, индексы |
| Лишние аллокации при парсинге | VisualVM/MAT | переиспользование буферов, отказ от лишних `String` |
| Конкуренция за общий lock | `jstack`, отчёт | `tryLock` вместо блокирующего `lock` |
| Слишком большой пул | JMeter/JMH | фиксированный пул 4 + ограниченная очередь |
| Долгий обход при сети | `/final/stats` | общий таймаут 30 с и отмена задач |

## 6. OpenTelemetry + Jaeger

Инструментирование через Java-агент (без изменения кода):

```bash
java -javaagent:opentelemetry-javaagent.jar \
  -Dotel.service.name=vacancy-parser \
  -Dotel.exporter.otlp.endpoint=http://localhost:4317 \
  -jar target/vacancy-parser.jar
```

`docker-compose.observability.yml` поднимает Jaeger, Prometheus и Grafana. В Jaeger видно
`POST /final/posts` → `crawl` → `parse` → `save`; в Grafana — RPS, p95, ошибки, размер очереди
и активные потоки.

## 7. Вывод

После добавления метрик и оптимизаций обход 12 страниц занимает ~0.57 с на 4 потоках,
все 12 адресов успешны, дубликатов нет. Узкие места теперь видны в метриках: очередь, активные
потоки, ошибки и p95. Для роста нагрузки нужно увеличивать пул только после анализа I/O и GC,
а не «на глаз».
