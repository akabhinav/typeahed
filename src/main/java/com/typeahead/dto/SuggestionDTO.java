package com.typeahead.dto;

import com.typeahead.model.SearchSuggestion;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for individual search suggestions.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SuggestionDTO {

    /**
     * The suggested word/phrase.
     */
    private String text;

    /**
     * Frequency/popularity score.
     */
    private long score;

    /**
     * Rank/position in the suggestion list (1-based).
     */
    private int rank;

    /**
     * Creates a SuggestionDTO from a SearchSuggestion model.
     *
     * @param suggestion The SearchSuggestion model
     * @param rank The rank position
     * @return A new SuggestionDTO
     */
    public static SuggestionDTO from(SearchSuggestion suggestion, int rank) {
        return new SuggestionDTO(
            suggestion.getWord(),
            suggestion.getFrequency(),
            rank
        );
    }
}
