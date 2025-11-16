package com.typeahead.controller;

import com.typeahead.dto.TypeaheadRequest;
import com.typeahead.dto.TypeaheadResponse;
import com.typeahead.service.TypeaheadService;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for typeahead/autocomplete search operations.
 *
 * This controller provides endpoints for:
 * - Search suggestions based on user input
 * - Real-time autocomplete functionality
 *
 * Rate limiting is applied to prevent abuse and ensure fair usage.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/typeahead")
@Tag(name = "Typeahead", description = "Typeahead autocomplete API")
public class TypeaheadController {

    private final TypeaheadService typeaheadService;

    @Autowired
    public TypeaheadController(TypeaheadService typeaheadService) {
        this.typeaheadService = typeaheadService;
    }

    /**
     * Searches for autocomplete suggestions based on the query prefix.
     *
     * @param query The search query/prefix
     * @param limit Maximum number of suggestions (default: 10, max: 100)
     * @param userId Optional user ID for tracking
     * @param sessionId Optional session ID for tracking
     * @param region Optional region for geographic suggestions
     * @return TypeaheadResponse with suggestions
     */
    @GetMapping("/search")
    @RateLimiter(name = "typeahead")
    @Operation(
        summary = "Search for autocomplete suggestions",
        description = "Returns top N autocomplete suggestions for the given query prefix, " +
                     "ranked by popularity/frequency"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Successfully retrieved suggestions",
            content = @Content(schema = @Schema(implementation = TypeaheadResponse.class))
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request parameters"
        ),
        @ApiResponse(
            responseCode = "429",
            description = "Too many requests - rate limit exceeded"
        ),
        @ApiResponse(
            responseCode = "500",
            description = "Internal server error"
        )
    })
    public ResponseEntity<TypeaheadResponse> search(
        @Parameter(description = "Search query/prefix", required = true)
        @RequestParam @NotBlank String query,

        @Parameter(description = "Maximum number of suggestions (1-100)")
        @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit,

        @Parameter(description = "User ID for tracking")
        @RequestParam(required = false) String userId,

        @Parameter(description = "Session ID for tracking")
        @RequestParam(required = false) String sessionId,

        @Parameter(description = "Geographic region")
        @RequestParam(required = false) String region
    ) {
        log.info("Received search request for query: '{}', limit: {}", query, limit);

        TypeaheadRequest request = new TypeaheadRequest();
        request.setQuery(query);
        request.setLimit(limit);
        request.setUserId(userId);
        request.setSessionId(sessionId);
        request.setRegion(region);

        TypeaheadResponse response = typeaheadService.search(request);

        return ResponseEntity.ok(response);
    }

    /**
     * POST endpoint for search (accepts JSON request body).
     *
     * @param request The TypeaheadRequest
     * @return TypeaheadResponse with suggestions
     */
    @PostMapping("/search")
    @RateLimiter(name = "typeahead")
    @Operation(
        summary = "Search for autocomplete suggestions (POST)",
        description = "POST version of search endpoint accepting JSON request body"
    )
    @ApiResponses(value = {
        @ApiResponse(
            responseCode = "200",
            description = "Successfully retrieved suggestions",
            content = @Content(schema = @Schema(implementation = TypeaheadResponse.class))
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid request"
        ),
        @ApiResponse(
            responseCode = "429",
            description = "Too many requests - rate limit exceeded"
        )
    })
    public ResponseEntity<TypeaheadResponse> searchPost(
        @Valid @RequestBody TypeaheadRequest request
    ) {
        log.info("Received POST search request for query: '{}'", request.getQuery());

        TypeaheadResponse response = typeaheadService.search(request);

        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint.
     *
     * @return Health status
     */
    @GetMapping("/health")
    @Operation(summary = "Health check", description = "Check if the service is running")
    @ApiResponse(responseCode = "200", description = "Service is healthy")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }

    /**
     * Gets service statistics.
     *
     * @return Statistics map
     */
    @GetMapping("/stats")
    @Operation(summary = "Get statistics", description = "Get service statistics and metrics")
    @ApiResponse(responseCode = "200", description = "Successfully retrieved statistics")
    public ResponseEntity<java.util.Map<String, Object>> getStatistics() {
        log.info("Received statistics request");
        java.util.Map<String, Object> stats = typeaheadService.getStatistics();
        return ResponseEntity.ok(stats);
    }
}
