package ru.tsu.tpm.vacancyparser.upp.jmh;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.annotations.Measurement;

/**
 * План JMH-бенчмарка: сравнить for, Stream и parallelStream на списке HTML-страниц.
 * Подключается как отдельный модуль/профиль, чтобы не тянуть JMH в runtime приложения.
 */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class ParserBenchmark {

    private List<String> pages = java.util.stream.IntStream.range(0, 10_000)
            .mapToObj(i -> "<html><body><h1>Java-разработчик " + i + "</h1></body></html>")
            .toList();

    @Benchmark
    public long forLoop() {
        long sum = 0;
        for (String page : pages) {
            sum += page.length();
        }
        return sum;
    }

    @Benchmark
    public long stream() {
        return pages.stream().mapToLong(String::length).sum();
    }

    @Benchmark
    public long parallelStream() {
        return pages.parallelStream().mapToLong(String::length).sum();
    }
}
