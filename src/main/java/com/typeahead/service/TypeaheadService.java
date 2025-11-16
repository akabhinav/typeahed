package com.typeahead.service;

import com.typeahead.dto.SuggestionDTO;
import com.typeahead.dto.TypeaheadRequest;
import com.typeahead.dto.TypeaheadResponse;
import com.typeahead.model.SearchQuery;
import com.typeahead.model.SearchSuggestion;
import com.typeahead.repository.SearchQueryRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Main service for handling typeahead/autocomplete requests.
 *
 * This service orchestrates:
 * - Search suggestion retrieval from Trie
 * - Query tracking and persistence
 * - Publishing update events to Kafka
 * - Metrics collection
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Service
public class TypeaheadService {

    private final TrieService trieService;
    private final SearchQueryRepository searchQueryRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Timer searchTimer;
    private final Counter searchCounter;
    private final Counter cacheHitCounter;

    @Autowired
    public TypeaheadService(
        TrieService trieService,
        SearchQueryRepository searchQueryRepository,
        KafkaTemplate<String, String> kafkaTemplate,
        MeterRegistry meterRegistry
    ) {
        this.trieService = trieService;
        this.searchQueryRepository = searchQueryRepository;
        this.kafkaTemplate = kafkaTemplate;

        // Initialize metrics
        this.searchTimer = Timer.builder("typeahead.search.duration")
            .description("Time taken to process search requests")
            .register(meterRegistry);
        this.searchCounter = Counter.builder("typeahead.search.count")
            .description("Total number of search requests")
            .register(meterRegistry);
        this.cacheHitCounter = Counter.builder("typeahead.cache.hits")
            .description("Number of cache hits")
            .register(meterRegistry);
    }

    /**
     * Processes a typeahead search request.
     *
     * @param request The TypeaheadRequest containing query and parameters
     * @return TypeaheadResponse with suggestions
     */
    public TypeaheadResponse search(TypeaheadRequest request) {
        long startTime = System.currentTimeMillis();

        try {
            searchCounter.increment();

            // Get suggestions from Trie
            List<SearchSuggestion> suggestions = trieService.getSuggestions(
                request.getQuery(),
                request.getLimit()
            );

            // Convert to DTOs with ranking
            List<SuggestionDTO> suggestionDTOs = IntStream.range(0, suggestions.size())
                .mapToObj(i -> SuggestionDTO.from(suggestions.get(i), i + 1))
                .collect(Collectors.toList());

            // Track the query asynchronously if enabled
            if (request.isTrackQuery()) {
                trackQueryAsync(request);
            }

            // Build response
            TypeaheadResponse response = new TypeaheadResponse(
                request.getQuery(),
                suggestionDTOs
            );

            long responseTime = System.currentTimeMillis() - startTime;
            response.setResponseTimeMs(responseTime);

            searchTimer.record(responseTime, java.util.concurrent.TimeUnit.MILLISECONDS);

            log.info("Search completed for query: '{}' in {}ms, returned {} suggestions",
                request.getQuery(), responseTime, suggestionDTOs.size());

            return response;

        } catch (Exception ex) {
            log.error("Error processing search request: {}", request.getQuery(), ex);
            throw new RuntimeException("Failed to process search request", ex);
        }
    }

    /**
     * Tracks the search query asynchronously for analytics and frequency updates.
     *
     * @param request The search request to track
     */
    private void trackQueryAsync(TypeaheadRequest request) {
        try {
            String query = request.getQuery().toLowerCase().trim();

            // Save to database for daily aggregation
            SearchQuery searchQuery = new SearchQuery();
            searchQuery.setQuery(query);
            searchQuery.setFrequency(1L);
            searchQuery.setSearchDate(LocalDateTime.now());
            searchQuery.setUserId(request.getUserId());
            searchQuery.setSessionId(request.getSessionId());
            searchQuery.setRegion(request.getRegion());
            searchQuery.setCreatedAt(LocalDateTime.now());
            searchQuery.setUpdatedAt(LocalDateTime.now());

            searchQueryRepository.save(searchQuery);

            // Publish to Kafka for real-time processing
            kafkaTemplate.send("search-queries", query);

            log.debug("Tracked query: {}", query);

        } catch (Exception ex) {
            log.error("Failed to track query: {}", request.getQuery(), ex);
            // Don't propagate exception - tracking is non-critical
        }
    }

    /**
     * Inserts or updates a search term with a specific frequency.
     *
     * @param query The search term
     * @param frequency The frequency count
     * @return true if successful
     */
    public boolean insertOrUpdate(String query, long frequency) {
        try {
            boolean exists = trieService.search(query);

            if (exists) {
                trieService.updateFrequency(query, frequency);
                log.info("Updated frequency for: {} to {}", query, frequency);
            } else {
                trieService.insert(query, frequency);
                log.info("Inserted new term: {} with frequency: {}", query, frequency);
            }

            return true;

        } catch (Exception ex) {
            log.error("Failed to insert/update query: {}", query, ex);
            return false;
        }
    }

    /**
     * Deletes a search term from the system.
     *
     * @param query The search term to delete
     * @return true if deleted successfully
     */
    public boolean deleteTerm(String query) {
        try {
            boolean result = trieService.delete(query);

            if (result) {
                log.info("Deleted term: {}", query);
                // Publish delete event to Kafka
                kafkaTemplate.send("search-updates", "DELETE:" + query);
            }

            return result;

        } catch (Exception ex) {
            log.error("Failed to delete query: {}", query, ex);
            return false;
        }
    }

    /**
     * Gets system statistics.
     *
     * @return Map of statistics
     */
    public java.util.Map<String, Object> getStatistics() {
        java.util.Map<String, Object> stats = new java.util.HashMap<>();
        stats.putAll(trieService.getStatistics());
        stats.put("totalSearches", searchCounter.count());
        stats.put("cacheHits", cacheHitCounter.count());

        return stats;
    }
}
