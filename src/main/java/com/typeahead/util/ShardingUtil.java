package com.typeahead.util;

import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for data sharding operations.
 *
 * This class provides methods for:
 * - Determining shard keys based on data
 * - Consistent hashing for distributed systems
 * - Load balancing across shards
 *
 * Sharding Strategy:
 * - Data is partitioned by the first character of search terms
 * - 26 shards for A-Z, plus 1 for special characters
 * - Each shard is independent and can be scaled separately
 *
 * Benefits:
 * - Reduces lock contention
 * - Enables horizontal scaling
 * - Improves cache locality
 * - Allows targeted optimization
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
public class ShardingUtil {

    private static final int ALPHABET_SHARDS = 26;
    private static final int TOTAL_SHARDS = ALPHABET_SHARDS + 1; // A-Z + special chars

    /**
     * Gets the shard ID for a given query.
     *
     * @param query The search query
     * @return Shard ID (0-26)
     */
    public static int getShardId(String query) {
        if (query == null || query.isEmpty()) {
            return ALPHABET_SHARDS; // Special chars shard
        }

        char firstChar = Character.toLowerCase(query.charAt(0));

        if (firstChar >= 'a' && firstChar <= 'z') {
            return firstChar - 'a'; // 0-25 for a-z
        }

        return ALPHABET_SHARDS; // 26 for special characters
    }

    /**
     * Gets the shard key (character) for a given query.
     *
     * @param query The search query
     * @return Shard key character
     */
    public static char getShardKey(String query) {
        if (query == null || query.isEmpty()) {
            return '#'; // Special char indicator
        }

        char firstChar = Character.toLowerCase(query.charAt(0));

        if (firstChar >= 'a' && firstChar <= 'z') {
            return firstChar;
        }

        return '#'; // Special characters
    }

    /**
     * Gets total number of shards.
     *
     * @return Total shard count
     */
    public static int getTotalShards() {
        return TOTAL_SHARDS;
    }

    /**
     * Gets all shard keys.
     *
     * @return List of shard keys
     */
    public static List<Character> getAllShardKeys() {
        List<Character> keys = new ArrayList<>();

        for (char c = 'a'; c <= 'z'; c++) {
            keys.add(c);
        }

        keys.add('#'); // Special chars

        return keys;
    }

    /**
     * Determines if a query belongs to a specific shard.
     *
     * @param query The search query
     * @param shardId The shard ID to check
     * @return true if query belongs to the shard
     */
    public static boolean belongsToShard(String query, int shardId) {
        return getShardId(query) == shardId;
    }

    /**
     * Computes consistent hash for distributed cache keys.
     * This ensures the same query always maps to the same cache node.
     *
     * @param query The search query
     * @param nodeCount Number of cache nodes
     * @return Node ID (0 to nodeCount-1)
     */
    public static int getConsistentHash(String query, int nodeCount) {
        if (nodeCount <= 0) {
            throw new IllegalArgumentException("Node count must be positive");
        }

        if (query == null || query.isEmpty()) {
            return 0;
        }

        // Use Java's String hashCode, then modulo to get node
        int hashCode = query.toLowerCase().hashCode();
        return Math.abs(hashCode % nodeCount);
    }

    /**
     * Creates a cache key for Redis with shard prefix.
     * This helps organize cache entries by shard.
     *
     * @param query The search query
     * @param limit The suggestion limit
     * @return Cache key
     */
    public static String createCacheKey(String query, int limit) {
        char shardKey = getShardKey(query);
        return String.format("typeahead:shard:%c:%s:%d", shardKey, query.toLowerCase(), limit);
    }

    /**
     * Estimates memory usage per shard.
     * Useful for capacity planning and monitoring.
     *
     * @param wordsPerShard Average words per shard
     * @param avgWordLength Average word length
     * @return Estimated memory in bytes
     */
    public static long estimateShardMemory(long wordsPerShard, int avgWordLength) {
        // Rough estimate:
        // - Each TrieNode: ~100 bytes (object overhead + map + fields)
        // - Each character needs a TrieNode
        // - End nodes store the full word
        long nodesPerWord = avgWordLength;
        long bytesPerNode = 100;
        long bytesPerWord = avgWordLength * 2; // String storage

        return wordsPerShard * (nodesPerWord * bytesPerNode + bytesPerWord);
    }

    /**
     * Gets recommended shard count for a given dataset size.
     *
     * @param totalWords Total number of words
     * @return Recommended shard count
     */
    public static int getRecommendedShardCount(long totalWords) {
        // For datasets under 1M words, 26 shards is sufficient
        if (totalWords < 1_000_000) {
            return TOTAL_SHARDS;
        }

        // For larger datasets, recommend more shards
        // Aim for ~50K words per shard
        int recommended = (int) (totalWords / 50_000);

        log.info("Recommended shard count for {} words: {}", totalWords, recommended);

        return Math.max(recommended, TOTAL_SHARDS);
    }
}
