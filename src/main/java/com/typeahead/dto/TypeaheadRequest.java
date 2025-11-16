package com.typeahead.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for typeahead search requests.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TypeaheadRequest {

    /**
     * The prefix/query to search for.
     */
    @NotBlank(message = "Query cannot be empty")
    private String query;

    /**
     * Maximum number of suggestions to return (default: 10).
     */
    @Min(value = 1, message = "Limit must be at least 1")
    @Max(value = 100, message = "Limit cannot exceed 100")
    private int limit = 10;

    /**
     * Optional user ID for personalization and tracking.
     */
    private String userId;

    /**
     * Optional session ID for tracking.
     */
    private String sessionId;

    /**
     * Optional region for geographic-based suggestions.
     */
    private String region;

    /**
     * Whether to track this query for frequency updates.
     */
    private boolean trackQuery = true;
}
