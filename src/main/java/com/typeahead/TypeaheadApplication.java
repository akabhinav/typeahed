package com.typeahead;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main Spring Boot application class for the Typeahead Autocomplete System.
 *
 * This application provides a highly scalable and distributed typeahead/autocomplete
 * system designed to handle 100M daily active users with low latency requirements.
 *
 * Key Features:
 * - Trie-based autocomplete with frequency-based ranking
 * - Distributed caching using Redis
 * - Asynchronous processing with Kafka
 * - Daily data updates via scheduled jobs
 * - High availability and fault tolerance
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableCaching
@EnableKafka
@EnableScheduling
@EnableAsync
public class TypeaheadApplication {

    public static void main(String[] args) {
        SpringApplication.run(TypeaheadApplication.class, args);
    }
}
