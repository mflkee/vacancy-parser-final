package ru.tsu.tpm.vacancyparser.finaltask.config;

import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.tsu.tpm.vacancyparser.finaltask.service.CrawlQueue;
import ru.tsu.tpm.vacancyparser.finaltask.service.VacancyCrawlService;
import ru.tsu.tpm.vacancyparser.finaltask.service.VacancyStorageService;

/**
 * Метрики УПП: состояние парсера, очередь, пул, результаты обхода.
 *
 * <p>Actuator автоматически отдаёт HTTP-метрики, а этот биндер добавляет предметные:
 * {@code upp_crawl_urls_total{result=...}}, {@code upp_vacancies_in_db}, {@code upp_crawl_queue_size},
 * {@code upp_crawl_pool_active}. Они видны в {@code /actuator/prometheus} и в Grafana.
 */
@Configuration
public class MetricsConfig {

    @Bean
    MeterBinder uppMetrics(
            VacancyCrawlService crawl,
            VacancyStorageService storage,
            CrawlQueue queue,
            @Qualifier("crawlExecutor") ExecutorService crawlExecutor) {
        return registry -> {
            Gauge.builder("upp.vacancies.in.db", storage, VacancyStorageService::count)
                    .description("Вакансий в H2")
                    .register(registry);
            Gauge.builder("upp.crawl.queue.size", queue, CrawlQueue::size)
                    .description("Адресов в очереди обхода")
                    .register(registry);
            Gauge.builder("upp.crawl.pool.active", crawlExecutor,
                            executor -> ((ThreadPoolExecutor) executor).getActiveCount())
                    .description("Активных потоков пула обхода")
                    .register(registry);
            FunctionCounter.builder("upp.crawl.urls", crawl, VacancyCrawlService::urlsSubmittedCount)
                    .tag("result", "submitted")
                    .description("Поставлено адресов в обход")
                    .register(registry);
            FunctionCounter.builder("upp.crawl.urls", crawl, VacancyCrawlService::urlsSucceededCount)
                    .tag("result", "success")
                    .description("Успешно разобрано адресов")
                    .register(registry);
            FunctionCounter.builder("upp.crawl.urls", crawl, VacancyCrawlService::urlsFailedCount)
                    .tag("result", "failed")
                    .description("Сбоев разбора")
                    .register(registry);
            FunctionCounter.builder("upp.crawl.records", crawl, VacancyCrawlService::savedCount)
                    .tag("result", "saved")
                    .description("Добавлено записей в H2")
                    .register(registry);
            FunctionCounter.builder("upp.crawl.records", crawl, VacancyCrawlService::updatedCount)
                    .tag("result", "updated")
                    .description("Обновлено записей в H2")
                    .register(registry);
        };
    }
}
