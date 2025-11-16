package com.typeahead.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Represents an update event for the Trie data structure.
 * These events are published to Kafka for distributed processing.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Unique event ID.
     */
    private String eventId;

    /**
     * Type of update operation.
     */
    private UpdateType updateType;

    /**
     * The search query/word to update.
     */
    private String query;

    /**
     * The frequency count or delta.
     */
    private long frequency;

    /**
     * Timestamp when the event was created.
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    /**
     * Source of the update (e.g., "user-search", "batch-update", "manual").
     */
    private String source;

    /**
     * Additional metadata (optional).
     */
    private String metadata;

    /**
     * Enum for update operation types.
     */
    public enum UpdateType {
        INSERT,
        UPDATE,
        DELETE,
        BATCH_UPDATE,
        REBUILD
    }

    /**
     * Constructor for creating a new update event.
     *
     * @param updateType The type of update
     * @param query The search query
     * @param frequency The frequency count
     */
    public UpdateEvent(UpdateType updateType, String query, long frequency) {
        this.eventId = java.util.UUID.randomUUID().toString();
        this.updateType = updateType;
        this.query = query;
        this.frequency = frequency;
        this.timestamp = LocalDateTime.now();
        this.source = "system";
    }
}
