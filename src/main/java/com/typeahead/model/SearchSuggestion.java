package com.typeahead.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Represents a search suggestion with associated metadata.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchSuggestion implements Serializable, Comparable<SearchSuggestion> {

    private static final long serialVersionUID = 1L;

    /**
     * The suggested word/phrase.
     */
    private String word;

    /**
     * Frequency/popularity count.
     */
    private long frequency;

    /**
     * Last updated timestamp (Unix epoch milliseconds).
     */
    private long lastUpdated;

    /**
     * Compares suggestions based on frequency (descending order).
     *
     * @param other The other SearchSuggestion to compare to
     * @return Negative if this has higher frequency, positive if lower
     */
    @Override
    public int compareTo(SearchSuggestion other) {
        // Sort by frequency descending, then alphabetically for ties
        int freqCompare = Long.compare(other.frequency, this.frequency);
        if (freqCompare != 0) {
            return freqCompare;
        }
        return this.word.compareTo(other.word);
    }
}
