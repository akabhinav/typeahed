package com.typeahead.scheduler;

import com.typeahead.service.DataUpdateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler for periodic data update jobs.
 *
 * This scheduler runs:
 * - Daily update of search term frequencies (runs at 2 AM daily)
 * - Periodic health checks and monitoring
 *
 * The daily update aggregates all search queries from the last 24 hours
 * and updates the Trie with new frequencies to ensure accurate autocomplete
 * suggestions based on recent user behavior.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Component
public class DailyUpdateScheduler {

    private final DataUpdateService dataUpdateService;

    @Autowired
    public DailyUpdateScheduler(DataUpdateService dataUpdateService) {
        this.dataUpdateService = dataUpdateService;
    }

    /**
     * Runs daily update of search term frequencies.
     * Scheduled to run at 2:00 AM every day (server time).
     *
     * This job:
     * 1. Fetches all search queries from the last 24 hours
     * 2. Aggregates frequencies by search term
     * 3. Updates the Trie with new frequencies
     * 4. Cleans up old data (older than 30 days)
     */
    @Scheduled(cron = "0 0 2 * * *") // Run at 2 AM daily
    public void performDailyUpdate() {
        log.info("===== Starting scheduled daily update =====");

        try {
            dataUpdateService.performDailyUpdate();
            log.info("===== Daily update completed successfully =====");

        } catch (Exception ex) {
            log.error("===== Daily update failed =====", ex);
            // In production, send alert to monitoring system
        }
    }

    /**
     * Periodic health check and statistics logging.
     * Runs every hour to monitor system health.
     */
    @Scheduled(fixedRate = 3600000) // Every hour (3600000 ms)
    public void logHealthMetrics() {
        log.info("Periodic health check - System is operational");
        // In production, this would collect and report metrics to monitoring system
    }

    /**
     * Alternative: Runs daily update at a fixed delay after application startup.
     * This is useful for testing or environments where cron may not be suitable.
     *
     * Uncomment to use fixed delay instead of cron.
     */
    // @Scheduled(fixedDelay = 86400000, initialDelay = 60000) // 24 hours delay, 1 min initial
    // public void performDailyUpdateFixedDelay() {
    //     log.info("===== Starting fixed-delay daily update =====");
    //     try {
    //         dataUpdateService.performDailyUpdate();
    //         log.info("===== Fixed-delay daily update completed =====");
    //     } catch (Exception ex) {
    //         log.error("===== Fixed-delay daily update failed =====", ex);
    //     }
    // }
}
