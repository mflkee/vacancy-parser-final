# vacancy-parser: анализ производительности
## Итоговое ДЗ УПП

Макеев Глеб Борисович · 5 семестр · 2026

---

## 1. Проект

`vacancy-parser-final` — многопоточный парсер вакансий на Spring Boot.

- пул `final-crawl-1..4`, ограниченная очередь задач;
- разбор HTML, пакетное сохранение в H2;
- REST: `/final/posts`, `/final/answer`, `/final/stats`;
- Actuator + Micrometer + Prometheus.

---

## 2. Что измеряем

| Метрика | Зачем |
|---|---|
| `upp_crawl_urls_total` | submitted / success / failed |
| `upp_crawl_records_total` | saved / updated |
| `upp_vacancies_in_db` | размер БД |
| `upp_crawl_queue_size` | очередь |
| `upp_crawl_pool_active` | активные потоки |
| `http_server_requests` | RPS, p95, ошибки |

---

## 3. Фактический прогон

```text
upp_crawl_urls_total{result="submitted"} 12
upp_crawl_urls_total{result="success"}   12
upp_crawl_urls_total{result="failed"}    0
upp_crawl_records_total{result="saved"}  12
upp_vacancies_in_db                      12
```

`/final/stats`: 4 потока, по 3 страницы на поток, обход 12 страниц — **0.57 с**.

---

## 4. JMeter

План: `docs/upp/jmeter/upp-load-test.jmx`

- 10 потоков, ramp-up 5 с, 10 итераций;
- GET `/final/answer` + POST `/final/posts`;
- проверки 200/201 и JSON;
- Summary Report: throughput, average, p95, errors.

---

## 5. JMH

`docs/upp/jmh/ParserBenchmark.java`

Сравниваем:

- `for` по списку страниц;
- `Stream`;
- `parallelStream`.

JMH убирает прогрев и JIT-шум; результат — выбор реализации парсинга.

---

## 6. Память и GC

```bash
jcmd <pid> GC.heap_info
jstat -gc <pid> 1000 20
jcmd <pid> GC.heap_dump /tmp/vacancy.hprof
```

VisualVM — Heap/GC/Threads; MAT — Leak Suspects и dominator tree.
Проверяем, что HTML-строки не держатся после разбора, а пул не плодит потоки.

---

## 7. Что нашли и исправили

| Проблема | Решение |
|---|---|
| дубликаты URL | upsert + `findByUrlIn` + уникальный индекс |
| N+1 при чтении | пакетные запросы |
| лишние аллокации | переиспользование буферов |
| конкуренция за lock | `tryLock` |
| слишком большой пул | 4 потока + ограниченная очередь |

---

## 8. OpenTelemetry + Jaeger

```bash
java -javaagent:opentelemetry-javaagent.jar \
  -Dotel.service.name=vacancy-parser \
  -Dotel.exporter.otlp.endpoint=http://localhost:4317 \
  -jar target/vacancy-parser.jar
```

`docs/upp/observability/docker-compose.observability.yml` — Jaeger, Prometheus, Grafana.
В Jaeger: `POST /final/posts` → `crawl` → `parse` → `save`.

---

## 9. Результат

- 12/12 страниц успешно, 0 ошибок;
- 4 потока, равномерная загрузка;
- обход 12 страниц — 0.57 с;
- метрики видны в `/actuator/prometheus`;
- узкие места: сеть/диск, размер пула, повторный парсинг.

---

## 10. Вывод

Метрики + JMeter/JMH + VisualVM дают полную картину: где очередь, где GC, где p95.
Оптимизировать нужно по данным, а не «на глаз»: пул, батчи, индексы, отмена задач по таймауту.
