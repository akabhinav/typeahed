package com.typeahead.service;

import com.typeahead.model.SearchQuery;
import com.typeahead.model.UpdateEvent;
import com.typeahead.repository.SearchQueryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Service for handling data updates to the Trie.
 *
 * This service manages:
 * - Daily batch updates from search query history
 * - Real-time updates via Kafka messages
 * - Aggregation of search frequencies
 * - Data cleanup and maintenance
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Service
public class DataUpdateService {

    private final TrieService trieService;
    private final SearchQueryRepository searchQueryRepository;

    @Autowired
    public DataUpdateService(
        TrieService trieService,
        SearchQueryRepository searchQueryRepository
    ) {
        this.trieService = trieService;
        this.searchQueryRepository = searchQueryRepository;
    }

    /**
     * Performs daily update of the Trie based on search query history.
     * This aggregates all queries from the last 24 hours and updates frequencies.
     */
    @Transactional
    public void performDailyUpdate() {
        log.info("Starting daily Trie update...");
        long startTime = System.currentTimeMillis();

        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime yesterday = now.minusDays(1);

            // Fetch all queries from the last 24 hours
            List<SearchQuery> queries = searchQueryRepository
                .findBySearchDateBetween(yesterday, now);

            log.info("Found {} search queries from the last 24 hours", queries.size());

            // Aggregate frequencies by query text
            Map<String, Long> aggregatedFrequencies = queries.stream()
                .collect(Collectors.groupingBy(
                    SearchQuery::getQuery,
                    Collectors.summingLong(SearchQuery::getFrequency)
                ));

            log.info("Aggregated into {} unique queries", aggregatedFrequencies.size());

            // Update Trie with new frequencies
            aggregatedFrequencies.forEach((query, frequency) -> {
                try {
                    if (trieService.search(query)) {
                        // Update existing entry
                        trieService.updateFrequency(query, frequency);
                    } else {
                        // Insert new entry
                        trieService.insert(query, frequency);
                    }
                } catch (Exception ex) {
                    log.error("Failed to update query: {}", query, ex);
                }
            });

            // Clean up old data (older than 30 days)
            LocalDateTime thirtyDaysAgo = now.minusDays(30);
            searchQueryRepository.deleteBySearchDateBefore(thirtyDaysAgo);

            long duration = System.currentTimeMillis() - startTime;
            log.info("Daily update completed in {}ms. Updated {} queries",
                duration, aggregatedFrequencies.size());

        } catch (Exception ex) {
            log.error("Error during daily update", ex);
            throw new RuntimeException("Daily update failed", ex);
        }
    }

    /**
     * Performs a complete rebuild of the Trie from historical data.
     * This is useful for recovery or initial setup.
     *
     * @param daysBack Number of days of history to include
     */
    @Transactional
    public CompletableFuture<Void> rebuildTrie(int daysBack) {
        return CompletableFuture.runAsync(() -> {
            log.info("Starting Trie rebuild with {} days of history", daysBack);
            long startTime = System.currentTimeMillis();

            try {
                // Clear existing data
                trieService.clearAll();

                LocalDateTime now = LocalDateTime.now();
                LocalDateTime cutoffDate = now.minusDays(daysBack);

                // Fetch all queries within the date range
                List<SearchQuery> queries = searchQueryRepository
                    .findBySearchDateBetween(cutoffDate, now);

                log.info("Found {} search queries for rebuild", queries.size());

                // Aggregate frequencies
                Map<String, Long> aggregatedFrequencies = queries.stream()
                    .collect(Collectors.groupingBy(
                        SearchQuery::getQuery,
                        Collectors.summingLong(SearchQuery::getFrequency)
                    ));

                // Insert into Trie
                aggregatedFrequencies.forEach((query, frequency) -> {
                    try {
                        trieService.insert(query, frequency);
                    } catch (Exception ex) {
                        log.error("Failed to insert query during rebuild: {}", query, ex);
                    }
                });

                long duration = System.currentTimeMillis() - startTime;
                log.info("Trie rebuild completed in {}ms. Inserted {} queries",
                    duration, aggregatedFrequencies.size());

            } catch (Exception ex) {
                log.error("Error during Trie rebuild", ex);
                throw new RuntimeException("Trie rebuild failed", ex);
            }
        });
    }

    /**
     * Handles real-time search query events from Kafka.
     * Updates the Trie immediately for popular searches.
     *
     * @param query The search query
     */
    @KafkaListener(topics = "search-queries", groupId = "typeahead-group")
    public void handleSearchQueryEvent(String query) {
        try {
            log.debug("Received search query event: {}", query);

            // For real-time updates, we can immediately increment the frequency
            // This provides a balance between real-time updates and batch processing
            trieService.updateFrequency(query, 1L);

        } catch (Exception ex) {
            log.error("Failed to handle search query event: {}", query, ex);
        }
    }

    /**
     * Handles update events from Kafka for manual updates.
     *
     * @param message The update message
     */
    @KafkaListener(topics = "search-updates", groupId = "typeahead-group")
    public void handleUpdateEvent(String message) {
        try {
            log.debug("Received update event: {}", message);

            if (message.startsWith("DELETE:")) {
                String query = message.substring(7);
                trieService.delete(query);
            } else if (message.startsWith("UPDATE:")) {
                // Format: UPDATE:query:frequency
                String[] parts = message.substring(7).split(":");
                if (parts.length == 2) {
                    String query = parts[0];
                    long frequency = Long.parseLong(parts[1]);
                    trieService.insert(query, frequency);
                }
            }

        } catch (Exception ex) {
            log.error("Failed to handle update event: {}", message, ex);
        }
    }

    /**
     * Batch insert or update multiple queries.
     *
     * @param queries Map of query to frequency
     * @return Number of successfully processed queries
     */
    public int batchUpdate(Map<String, Long> queries) {
        log.info("Starting batch update of {} queries", queries.size());
        int successCount = 0;

        for (Map.Entry<String, Long> entry : queries.entrySet()) {
            try {
                String query = entry.getKey();
                long frequency = entry.getValue();

                if (trieService.search(query)) {
                    trieService.updateFrequency(query, frequency);
                } else {
                    trieService.insert(query, frequency);
                }

                successCount++;

            } catch (Exception ex) {
                log.error("Failed to process query in batch: {}", entry.getKey(), ex);
            }
        }

        log.info("Batch update completed. Successfully processed {}/{} queries",
            successCount, queries.size());

        return successCount;
    }
}
