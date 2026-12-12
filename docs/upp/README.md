# УПП — итоговое ДЗ

**Проект:** `vacancy-parser-final` (Spring Boot, многопоточный парсер вакансий).
**Студент:** Макеев Глеб Борисович.

| Файл | Что это |
|---|---|
| [`UPP_FINAL_REPORT.md`](UPP_FINAL_REPORT.md) / `.pdf` | отчёт: метрики, JMeter/JMH, GC, оптимизации, OTel |
| [`UPP_FINAL_PRESENTATION.md`](UPP_FINAL_PRESENTATION.md) / `.pdf` | презентация анализа производительности |
| [`jmeter/upp-load-test.jmx`](jmeter/upp-load-test.jmx) | JMeter-план: GET + POST, 10 потоков, проверки |
| [`jmh/ParserBenchmark.java`](jmh/ParserBenchmark.java) | JMH-бенчмарк for / Stream / parallelStream |
| [`observability/docker-compose.observability.yml`](observability/docker-compose.observability.yml) | Prometheus + Grafana + Jaeger |
| [`observability/prometheus.yml`](observability/prometheus.yml) | scrape `/actuator/prometheus` |
| [`observability/grafana-dashboard.json`](observability/grafana-dashboard.json) | дашборд RPS / p95 / очередь / потоки |

## Быстрый запуск

```bash
mvn -DskipTests package
java -jar target/vacancy-parser.jar --server.port=8081
curl -s localhost:8081/actuator/health
curl -s localhost:8081/actuator/prometheus | grep '^upp_'
curl -s localhost:8081/final/stats
```

Метрики `upp_crawl_urls_total`, `upp_crawl_records_total`, `upp_vacancies_in_db`,
`upp_crawl_queue_size`, `upp_crawl_pool_active` регистрируются в `MetricsConfig`.
