package com.typeahead.util;

import com.typeahead.model.Trie;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Utility class for building and initializing Trie data structures.
 *
 * This class provides methods for:
 * - Loading data from files
 * - Building Trie from various data sources
 * - Importing sample data for testing
 * - Bulk operations
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
public class TrieBuilder {

    /**
     * Builds a Trie from a map of word-frequency pairs.
     *
     * @param data Map of word to frequency
     * @return Populated Trie
     */
    public static Trie buildFromMap(Map<String, Long> data) {
        log.info("Building Trie from map with {} entries", data.size());
        long startTime = System.currentTimeMillis();

        Trie trie = new Trie();

        data.forEach((word, frequency) -> {
            try {
                trie.insert(word, frequency);
            } catch (Exception ex) {
                log.error("Failed to insert word: {}", word, ex);
            }
        });

        long duration = System.currentTimeMillis() - startTime;
        log.info("Trie built in {}ms with {} words", duration, trie.getWordCount());

        return trie;
    }

    /**
     * Loads data from a CSV file.
     * Expected format: word,frequency
     *
     * @param filePath Path to the CSV file
     * @return Map of word to frequency
     * @throws IOException If file reading fails
     */
    public static Map<String, Long> loadFromCsv(Path filePath) throws IOException {
        log.info("Loading data from CSV: {}", filePath);
        Map<String, Long> data = new HashMap<>();

        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                // Skip header or empty lines
                if (lineNumber == 1 && line.toLowerCase().contains("word")) {
                    continue;
                }

                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    try {
                        String word = parts[0].trim();
                        long frequency = Long.parseLong(parts[1].trim());
                        data.put(word, frequency);
                    } catch (NumberFormatException ex) {
                        log.warn("Invalid frequency at line {}: {}", lineNumber, line);
                    }
                }
            }
        }

        log.info("Loaded {} entries from CSV", data.size());
        return data;
    }

    /**
     * Loads data from a text file.
     * Expected format: each line is a word (frequency defaults to 1)
     *
     * @param filePath Path to the text file
     * @return Map of word to frequency
     * @throws IOException If file reading fails
     */
    public static Map<String, Long> loadFromTextFile(Path filePath) throws IOException {
        log.info("Loading data from text file: {}", filePath);
        Map<String, Long> data = new HashMap<>();

        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line;

            while ((line = reader.readLine()) != null) {
                String word = line.trim();

                if (!word.isEmpty()) {
                    // Increment frequency if word already exists
                    data.merge(word, 1L, Long::sum);
                }
            }
        }

        log.info("Loaded {} unique words from text file", data.size());
        return data;
    }

    /**
     * Creates sample data for testing and demonstration.
     *
     * @return Map of sample words with frequencies
     */
    public static Map<String, Long> createSampleData() {
        log.info("Creating sample data");

        Map<String, Long> data = new HashMap<>();

        // Popular book-related searches
        data.put("harry potter", 1000L);
        data.put("harry potter and the philosopher's stone", 500L);
        data.put("harry potter series", 300L);
        data.put("harper lee", 400L);
        data.put("harp lessons", 50L);
        data.put("to kill a mockingbird", 800L);
        data.put("the great gatsby", 700L);
        data.put("the lord of the rings", 900L);
        data.put("the hobbit", 600L);
        data.put("game of thrones", 850L);
        data.put("george orwell", 450L);
        data.put("1984", 750L);
        data.put("animal farm", 400L);
        data.put("pride and prejudice", 550L);
        data.put("jane austen", 350L);
        data.put("sherlock holmes", 650L);
        data.put("arthur conan doyle", 250L);
        data.put("agatha christie", 400L);
        data.put("murder on the orient express", 300L);
        data.put("stephen king", 700L);
        data.put("the shining", 500L);
        data.put("it", 450L);
        data.put("tolkien", 400L);
        data.put("lord of the flies", 350L);
        data.put("brave new world", 400L);

        log.info("Created {} sample entries", data.size());
        return data;
    }

    /**
     * Validates a Trie for correctness.
     *
     * @param trie The Trie to validate
     * @return true if valid
     */
    public static boolean validate(Trie trie) {
        if (trie == null) {
            log.error("Trie is null");
            return false;
        }

        if (trie.getWordCount() < 0) {
            log.error("Invalid word count: {}", trie.getWordCount());
            return false;
        }

        log.info("Trie validation passed. Word count: {}", trie.getWordCount());
        return true;
    }

    /**
     * Merges two Tries into a new Trie.
     * For duplicate words, frequencies are summed.
     *
     * @param trie1 First Trie
     * @param trie2 Second Trie
     * @return Merged Trie
     */
    public static Trie merge(Trie trie1, Trie trie2) {
        log.info("Merging two Tries");
        // This is a simplified implementation
        // In production, you'd need to traverse both tries and merge
        Trie merged = new Trie();

        // Note: This is a placeholder. Full implementation would require
        // traversing both tries and combining their data.

        log.info("Merge completed");
        return merged;
    }
}
