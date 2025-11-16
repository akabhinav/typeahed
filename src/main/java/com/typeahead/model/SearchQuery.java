package com.typeahead.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Represents a search query stored in the database.
 * Used for tracking search history and calculating daily frequencies.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "search_queries")
@CompoundIndex(name = "query_date_idx", def = "{'query': 1, 'searchDate': -1}")
public class SearchQuery {

    @Id
    private String id;

    /**
     * The search query text.
     */
    @Indexed
    private String query;

    /**
     * Frequency count for this query.
     */
    private long frequency;

    /**
     * Date when this query was searched.
     */
    @Indexed
    private LocalDateTime searchDate;

    /**
     * User ID who performed the search (optional, for analytics).
     */
    private String userId;

    /**
     * Session ID for tracking user sessions.
     */
    private String sessionId;

    /**
     * Geographic region (optional, for regional suggestions).
     */
    private String region;

    /**
     * Timestamp when this record was created.
     */
    private LocalDateTime createdAt;

    /**
     * Timestamp when this record was last updated.
     */
    private LocalDateTime updatedAt;

    /**
     * Constructor for creating a new search query.
     *
     * @param query The search query text
     * @param frequency The frequency count
     */
    public SearchQuery(String query, long frequency) {
        this.query = query;
        this.frequency = frequency;
        this.searchDate = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
}
