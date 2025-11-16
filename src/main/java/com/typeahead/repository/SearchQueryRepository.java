package com.typeahead.repository;

import com.typeahead.model.SearchQuery;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for SearchQuery entity.
 * Provides data access operations for search query tracking.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Repository
public interface SearchQueryRepository extends MongoRepository<SearchQuery, String> {

    /**
     * Finds a search query by its text.
     *
     * @param query The query text
     * @return Optional containing the SearchQuery if found
     */
    Optional<SearchQuery> findByQuery(String query);

    /**
     * Finds all search queries within a date range.
     *
     * @param startDate Start date
     * @param endDate End date
     * @return List of SearchQuery objects
     */
    List<SearchQuery> findBySearchDateBetween(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Finds top N most frequent queries within a date range.
     *
     * @param startDate Start date
     * @param endDate End date
     * @return List of SearchQuery objects ordered by frequency descending
     */
    @Query(value = "{'searchDate': {$gte: ?0, $lte: ?1}}", sort = "{'frequency': -1}")
    List<SearchQuery> findTopQueriesByDateRange(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Aggregates frequency by query for a date range.
     * This is used for daily batch updates to the Trie.
     *
     * @param startDate Start date
     * @param endDate End date
     * @return List of query-frequency pairs
     */
    @Query(value = "{'searchDate': {$gte: ?0, $lte: ?1}}")
    List<SearchQuery> findQueriesForAggregation(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Deletes all queries older than the specified date.
     *
     * @param date The cutoff date
     */
    void deleteBySearchDateBefore(LocalDateTime date);
}
