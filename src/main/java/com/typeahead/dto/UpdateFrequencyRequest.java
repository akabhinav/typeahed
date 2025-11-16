package com.typeahead.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for updating frequency of search terms.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFrequencyRequest {

    /**
     * The search term to update.
     */
    @NotBlank(message = "Query cannot be empty")
    private String query;

    /**
     * The new frequency value or delta to add.
     */
    @NotNull(message = "Frequency is required")
    private Long frequency;

    /**
     * Whether to replace the frequency (true) or add to it (false).
     */
    private boolean replace = false;
}
