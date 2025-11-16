package com.typeahead.controller;

import com.typeahead.dto.UpdateFrequencyRequest;
import com.typeahead.service.DataUpdateService;
import com.typeahead.service.TypeaheadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST controller for administrative operations.
 *
 * This controller provides endpoints for:
 * - Manual data updates and insertions
 * - Batch operations
 * - Triggering daily updates
 * - System maintenance
 *
 * SECURITY NOTE: In production, these endpoints should be secured with
 * authentication and authorization (e.g., Spring Security with admin role).
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin", description = "Administrative operations API")
public class AdminController {

    private final TypeaheadService typeaheadService;
    private final DataUpdateService dataUpdateService;

    @Autowired
    public AdminController(
        TypeaheadService typeaheadService,
        DataUpdateService dataUpdateService
    ) {
        this.typeaheadService = typeaheadService;
        this.dataUpdateService = dataUpdateService;
    }

    /**
     * Manually inserts or updates a search term with a specific frequency.
     *
     * @param request The update request
     * @return Success response
     */
    @PostMapping("/update")
    @Operation(
        summary = "Update search term frequency",
        description = "Manually insert or update a search term with a specific frequency"
    )
    @ApiResponse(responseCode = "200", description = "Successfully updated")
    public ResponseEntity<Map<String, Object>> updateFrequency(
        @Valid @RequestBody UpdateFrequencyRequest request
    ) {
        log.info("Received update request for query: '{}', frequency: {}",
            request.getQuery(), request.getFrequency());

        boolean success = typeaheadService.insertOrUpdate(
            request.getQuery(),
            request.getFrequency()
        );

        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("query", request.getQuery());
        response.put("frequency", request.getFrequency());

        return ResponseEntity.ok(response);
    }

    /**
     * Deletes a search term from the system.
     *
     * @param query The search term to delete
     * @return Success response
     */
    @DeleteMapping("/delete")
    @Operation(
        summary = "Delete search term",
        description = "Remove a search term from the autocomplete system"
    )
    @ApiResponse(responseCode = "200", description = "Successfully deleted")
    public ResponseEntity<Map<String, Object>> deleteTerm(
        @Parameter(description = "Search term to delete", required = true)
        @RequestParam String query
    ) {
        log.info("Received delete request for query: '{}'", query);

        boolean success = typeaheadService.deleteTerm(query);

        Map<String, Object> response = new HashMap<>();
        response.put("success", success);
        response.put("query", query);

        return ResponseEntity.ok(response);
    }

    /**
     * Batch updates multiple search terms.
     *
     * @param queries Map of query to frequency
     * @return Success response with count
     */
    @PostMapping("/batch-update")
    @Operation(
        summary = "Batch update search terms",
        description = "Update multiple search terms in a single request"
    )
    @ApiResponse(responseCode = "200", description = "Batch update completed")
    public ResponseEntity<Map<String, Object>> batchUpdate(
        @RequestBody Map<String, Long> queries
    ) {
        log.info("Received batch update request for {} queries", queries.size());

        int successCount = dataUpdateService.batchUpdate(queries);

        Map<String, Object> response = new HashMap<>();
        response.put("total", queries.size());
        response.put("successful", successCount);
        response.put("failed", queries.size() - successCount);

        return ResponseEntity.ok(response);
    }

    /**
     * Triggers the daily update process manually.
     *
     * @return Success response
     */
    @PostMapping("/trigger-daily-update")
    @Operation(
        summary = "Trigger daily update",
        description = "Manually trigger the daily frequency update process"
    )
    @ApiResponse(responseCode = "200", description = "Daily update started")
    public ResponseEntity<Map<String, String>> triggerDailyUpdate() {
        log.info("Manually triggering daily update");

        try {
            dataUpdateService.performDailyUpdate();

            Map<String, String> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Daily update completed");

            return ResponseEntity.ok(response);

        } catch (Exception ex) {
            log.error("Daily update failed", ex);

            Map<String, String> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", ex.getMessage());

            return ResponseEntity.status(500).body(response);
        }
    }

    /**
     * Triggers a complete rebuild of the Trie from historical data.
     *
     * @param daysBack Number of days of history to include (default: 30)
     * @return Success response
     */
    @PostMapping("/rebuild-trie")
    @Operation(
        summary = "Rebuild Trie",
        description = "Rebuild the entire Trie from historical search data"
    )
    @ApiResponse(responseCode = "202", description = "Rebuild started asynchronously")
    public ResponseEntity<Map<String, Object>> rebuildTrie(
        @Parameter(description = "Number of days of history to include")
        @RequestParam(defaultValue = "30") int daysBack
    ) {
        log.info("Starting Trie rebuild with {} days of history", daysBack);

        CompletableFuture<Void> future = dataUpdateService.rebuildTrie(daysBack);

        Map<String, Object> response = new HashMap<>();
        response.put("status", "started");
        response.put("message", "Trie rebuild started asynchronously");
        response.put("daysBack", daysBack);

        return ResponseEntity.accepted().body(response);
    }

    /**
     * Gets detailed system statistics.
     *
     * @return Statistics map
     */
    @GetMapping("/statistics")
    @Operation(
        summary = "Get system statistics",
        description = "Get detailed system statistics and metrics"
    )
    @ApiResponse(responseCode = "200", description = "Successfully retrieved statistics")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        log.info("Received admin statistics request");

        Map<String, Object> stats = typeaheadService.getStatistics();

        return ResponseEntity.ok(stats);
    }
}
