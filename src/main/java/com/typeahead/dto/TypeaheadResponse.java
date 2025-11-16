package com.typeahead.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for typeahead search responses.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TypeaheadResponse {

    /**
     * The original query/prefix.
     */
    private String query;

    /**
     * List of suggested words/phrases.
     */
    private List<SuggestionDTO> suggestions;

    /**
     * Number of suggestions returned.
     */
    private int count;

    /**
     * Response time in milliseconds.
     */
    private long responseTimeMs;

    /**
     * Whether the response was served from cache.
     */
    private boolean fromCache;

    /**
     * Timestamp when the response was generated.
     */
    private long timestamp;

    /**
     * Constructor for creating a response.
     *
     * @param query The original query
     * @param suggestions List of suggestions
     */
    public TypeaheadResponse(String query, List<SuggestionDTO> suggestions) {
        this.query = query;
        this.suggestions = suggestions;
        this.count = suggestions != null ? suggestions.size() : 0;
        this.timestamp = System.currentTimeMillis();
        this.fromCache = false;
    }
}
