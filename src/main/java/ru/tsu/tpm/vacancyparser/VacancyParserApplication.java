package ru.tsu.tpm.vacancyparser;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Точка входа: многопоточный парсер вакансий (итоговое ДЗ, вариант 3).
 */
@SpringBootApplication
public class VacancyParserApplication {

    public static void main(String[] args) {
        SpringApplication.run(VacancyParserApplication.class, args);
    }
}
