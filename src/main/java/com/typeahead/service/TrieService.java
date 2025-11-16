package com.typeahead.service;

import com.typeahead.model.SearchSuggestion;
import com.typeahead.model.Trie;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for managing Trie operations with caching and sharding support.
 *
 * This service provides:
 * - In-memory Trie storage with sharding by prefix
 * - Distributed caching via Redis
 * - Circuit breaker for fault tolerance
 * - Thread-safe concurrent operations
 *
 * Sharding Strategy:
 * - Shards are partitioned by the first character of the search term
 * - Each shard maintains its own Trie instance
 * - Reduces lock contention and improves scalability
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Service
public class TrieService {

    private static final int SHARD_COUNT = 26; // A-Z
    private static final String CACHE_NAME = "typeahead";

    /**
     * Map of Trie shards indexed by first character.
     * Using ConcurrentHashMap for thread-safe access.
     */
    private final Map<Character, Trie> trieShards;

    /**
     * Single shared Trie for non-alphabetic characters.
     */
    private final Trie specialCharTrie;

    @Autowired
    public TrieService() {
        this.trieShards = new ConcurrentHashMap<>();
        this.specialCharTrie = new Trie();
        initializeShards();
    }

    /**
     * Initializes Trie shards for each letter A-Z.
     */
    private void initializeShards() {
        for (char c = 'a'; c <= 'z'; c++) {
            trieShards.put(c, new Trie());
        }
        log.info("Initialized {} Trie shards", SHARD_COUNT);
    }

    /**
     * Gets the appropriate Trie shard for a given query.
     *
     * @param query The search query
     * @return The Trie instance for this query
     */
    private Trie getTrieShard(String query) {
        if (query == null || query.isEmpty()) {
            return specialCharTrie;
        }

        char firstChar = Character.toLowerCase(query.charAt(0));
        if (firstChar >= 'a' && firstChar <= 'z') {
            return trieShards.get(firstChar);
        }

        return specialCharTrie;
    }

    /**
     * Inserts a word with its frequency into the appropriate Trie shard.
     *
     * @param word The word to insert
     * @param frequency The frequency count
     * @return true if inserted successfully
     */
    @CacheEvict(value = CACHE_NAME, key = "#word.substring(0, T(Math).min(3, #word.length()))")
    public boolean insert(String word, long frequency) {
        if (word == null || word.trim().isEmpty()) {
            log.warn("Attempted to insert null or empty word");
            return false;
        }

        Trie trie = getTrieShard(word);
        boolean result = trie.insert(word, frequency);

        if (result) {
            log.debug("Inserted word: {} with frequency: {}", word, frequency);
        }

        return result;
    }

    /**
     * Updates the frequency of a word in the Trie.
     *
     * @param word The word to update
     * @param frequencyDelta The amount to add to current frequency
     */
    @CacheEvict(value = CACHE_NAME, key = "#word.substring(0, T(Math).min(3, #word.length()))")
    public void updateFrequency(String word, long frequencyDelta) {
        if (word == null || word.trim().isEmpty()) {
            return;
        }

        Trie trie = getTrieShard(word);
        trie.updateFrequency(word, frequencyDelta);
        log.debug("Updated frequency for: {} by {}", word, frequencyDelta);
    }

    /**
     * Gets autocomplete suggestions for the given prefix.
     * Results are cached in Redis for faster subsequent queries.
     *
     * @param prefix The search prefix
     * @param limit Maximum number of suggestions
     * @return List of SearchSuggestion objects
     */
    @Cacheable(value = CACHE_NAME, key = "#prefix + '_' + #limit")
    @CircuitBreaker(name = "typeahead", fallbackMethod = "getSuggestionsFallback")
    public List<SearchSuggestion> getSuggestions(String prefix, int limit) {
        if (prefix == null || prefix.trim().isEmpty()) {
            log.debug("Empty prefix provided");
            return Collections.emptyList();
        }

        Trie trie = getTrieShard(prefix);
        List<SearchSuggestion> suggestions = trie.getSuggestions(prefix, limit);

        log.debug("Found {} suggestions for prefix: {}", suggestions.size(), prefix);
        return suggestions;
    }

    /**
     * Fallback method when circuit breaker is open.
     *
     * @param prefix The search prefix
     * @param limit Maximum number of suggestions
     * @param ex The exception that triggered the fallback
     * @return Empty list
     */
    public List<SearchSuggestion> getSuggestionsFallback(String prefix, int limit, Throwable ex) {
        log.error("Circuit breaker activated for prefix: {}. Error: {}", prefix, ex.getMessage());
        return Collections.emptyList();
    }

    /**
     * Searches if a word exists in the Trie.
     *
     * @param word The word to search
     * @return true if exists, false otherwise
     */
    public boolean search(String word) {
        if (word == null || word.trim().isEmpty()) {
            return false;
        }

        Trie trie = getTrieShard(word);
        return trie.search(word);
    }

    /**
     * Checks if any word starts with the given prefix.
     *
     * @param prefix The prefix to check
     * @return true if prefix exists, false otherwise
     */
    public boolean startsWith(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return false;
        }

        Trie trie = getTrieShard(prefix);
        return trie.startsWith(prefix);
    }

    /**
     * Deletes a word from the Trie.
     *
     * @param word The word to delete
     * @return true if deleted successfully
     */
    @CacheEvict(value = CACHE_NAME, key = "#word.substring(0, T(Math).min(3, #word.length()))")
    public boolean delete(String word) {
        if (word == null || word.trim().isEmpty()) {
            return false;
        }

        Trie trie = getTrieShard(word);
        boolean result = trie.delete(word);

        if (result) {
            log.info("Deleted word: {}", word);
        }

        return result;
    }

    /**
     * Clears all data from all Trie shards.
     */
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void clearAll() {
        trieShards.values().forEach(Trie::clear);
        specialCharTrie.clear();
        log.info("Cleared all Trie shards");
    }

    /**
     * Gets the total word count across all shards.
     *
     * @return Total number of words
     */
    public long getTotalWordCount() {
        long count = trieShards.values().stream()
            .mapToLong(Trie::getWordCount)
            .sum();
        count += specialCharTrie.getWordCount();
        return count;
    }

    /**
     * Gets statistics about the Trie shards.
     *
     * @return Map of shard statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new ConcurrentHashMap<>();
        stats.put("totalWords", getTotalWordCount());
        stats.put("shardCount", SHARD_COUNT);

        Map<Character, Long> shardCounts = new ConcurrentHashMap<>();
        trieShards.forEach((key, trie) ->
            shardCounts.put(key, trie.getWordCount())
        );
        stats.put("shardWordCounts", shardCounts);

        return stats;
    }
}
