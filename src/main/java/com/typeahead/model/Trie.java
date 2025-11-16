package com.typeahead.model;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe Trie (Prefix Tree) implementation for autocomplete functionality.
 *
 * This Trie supports:
 * - Insertion of words with frequency counts
 * - Prefix-based searching
 * - Top-K suggestions based on frequency
 * - Thread-safe concurrent operations using ReadWriteLock
 *
 * Time Complexity:
 * - Insert: O(L) where L is the length of the word
 * - Search: O(L + N*log(K)) where N is number of suggestions and K is limit
 * - Delete: O(L)
 *
 * Space Complexity: O(ALPHABET_SIZE * N * L) where N is number of words
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Component
public class Trie implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_MAX_SUGGESTIONS = 10;

    /**
     * Root node of the Trie.
     */
    private final TrieNode root;

    /**
     * ReadWriteLock for thread-safe operations.
     * Multiple readers can access simultaneously, but writers get exclusive access.
     */
    private final ReadWriteLock lock;

    /**
     * Total number of words in the Trie.
     */
    private volatile long wordCount;

    /**
     * Default constructor initializing the Trie.
     */
    public Trie() {
        this.root = new TrieNode();
        this.lock = new ReentrantReadWriteLock();
        this.wordCount = 0;
    }

    /**
     * Inserts a word into the Trie with the given frequency.
     *
     * @param word The word to insert (case-insensitive)
     * @param frequency The frequency/popularity count
     * @return true if inserted successfully, false otherwise
     */
    public boolean insert(String word, long frequency) {
        if (word == null || word.trim().isEmpty()) {
            log.warn("Attempted to insert null or empty word");
            return false;
        }

        word = word.toLowerCase().trim();

        lock.writeLock().lock();
        try {
            TrieNode current = root;

            for (char ch : word.toCharArray()) {
                if (!current.hasChild(ch)) {
                    current.putChild(ch, new TrieNode());
                }
                current = current.getChild(ch);
            }

            // Mark as end of word and set frequency
            if (!current.isEndOfWord()) {
                wordCount++;
            }

            current.setEndOfWord(true);
            current.setWord(word);
            current.setFrequency(frequency);

            log.debug("Inserted word: {} with frequency: {}", word, frequency);
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Updates the frequency of an existing word or inserts if not exists.
     *
     * @param word The word to update
     * @param frequencyDelta The amount to add to current frequency
     */
    public void updateFrequency(String word, long frequencyDelta) {
        if (word == null || word.trim().isEmpty()) {
            return;
        }

        word = word.toLowerCase().trim();

        lock.writeLock().lock();
        try {
            TrieNode current = root;

            for (char ch : word.toCharArray()) {
                if (!current.hasChild(ch)) {
                    current.putChild(ch, new TrieNode());
                }
                current = current.getChild(ch);
            }

            if (!current.isEndOfWord()) {
                wordCount++;
                current.setEndOfWord(true);
                current.setWord(word);
            }

            current.incrementFrequency(frequencyDelta);
            log.debug("Updated frequency for word: {} by {}", word, frequencyDelta);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Searches for autocomplete suggestions based on the given prefix.
     *
     * @param prefix The prefix to search for
     * @param limit Maximum number of suggestions to return
     * @return List of SearchSuggestion objects sorted by frequency (descending)
     */
    public List<SearchSuggestion> getSuggestions(String prefix, int limit) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return Collections.emptyList();
        }

        prefix = prefix.toLowerCase().trim();
        limit = (limit <= 0) ? DEFAULT_MAX_SUGGESTIONS : limit;

        lock.readLock().lock();
        try {
            // Find the node corresponding to the prefix
            TrieNode current = root;
            for (char ch : prefix.toCharArray()) {
                if (!current.hasChild(ch)) {
                    log.debug("No suggestions found for prefix: {}", prefix);
                    return Collections.emptyList();
                }
                current = current.getChild(ch);
            }

            // Collect all words with this prefix
            List<SearchSuggestion> suggestions = new ArrayList<>();
            collectSuggestions(current, suggestions);

            // Sort by frequency (descending) and return top K
            suggestions.sort((a, b) -> Long.compare(b.getFrequency(), a.getFrequency()));

            List<SearchSuggestion> topSuggestions = suggestions.subList(
                0, Math.min(limit, suggestions.size())
            );

            log.debug("Found {} suggestions for prefix: {}", topSuggestions.size(), prefix);
            return topSuggestions;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Recursively collects all words from the given node.
     *
     * @param node The starting node
     * @param suggestions List to accumulate suggestions
     */
    private void collectSuggestions(TrieNode node, List<SearchSuggestion> suggestions) {
        if (node == null) {
            return;
        }

        if (node.isEndOfWord()) {
            suggestions.add(new SearchSuggestion(
                node.getWord(),
                node.getFrequency(),
                node.getLastUpdated()
            ));
        }

        // Recursively collect from all children
        for (TrieNode child : node.getChildren().values()) {
            collectSuggestions(child, suggestions);
        }
    }

    /**
     * Searches if a word exists in the Trie.
     *
     * @param word The word to search for
     * @return true if word exists, false otherwise
     */
    public boolean search(String word) {
        if (word == null || word.trim().isEmpty()) {
            return false;
        }

        word = word.toLowerCase().trim();

        lock.readLock().lock();
        try {
            TrieNode current = root;

            for (char ch : word.toCharArray()) {
                if (!current.hasChild(ch)) {
                    return false;
                }
                current = current.getChild(ch);
            }

            return current.isEndOfWord();
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Checks if any word in the Trie starts with the given prefix.
     *
     * @param prefix The prefix to check
     * @return true if prefix exists, false otherwise
     */
    public boolean startsWith(String prefix) {
        if (prefix == null || prefix.trim().isEmpty()) {
            return false;
        }

        prefix = prefix.toLowerCase().trim();

        lock.readLock().lock();
        try {
            TrieNode current = root;

            for (char ch : prefix.toCharArray()) {
                if (!current.hasChild(ch)) {
                    return false;
                }
                current = current.getChild(ch);
            }

            return true;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Deletes a word from the Trie.
     *
     * @param word The word to delete
     * @return true if deleted successfully, false if word doesn't exist
     */
    public boolean delete(String word) {
        if (word == null || word.trim().isEmpty()) {
            return false;
        }

        word = word.toLowerCase().trim();

        lock.writeLock().lock();
        try {
            boolean deleted = deleteHelper(root, word, 0);
            if (deleted) {
                wordCount--;
                log.debug("Deleted word: {}", word);
            }
            return deleted;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Helper method for recursive deletion.
     *
     * @param current Current node
     * @param word Word to delete
     * @param index Current character index
     * @return true if current node should be deleted
     */
    private boolean deleteHelper(TrieNode current, String word, int index) {
        if (index == word.length()) {
            if (!current.isEndOfWord()) {
                return false;
            }
            current.setEndOfWord(false);
            return current.getChildren().isEmpty();
        }

        char ch = word.charAt(index);
        TrieNode child = current.getChild(ch);

        if (child == null) {
            return false;
        }

        boolean shouldDeleteChild = deleteHelper(child, word, index + 1);

        if (shouldDeleteChild) {
            current.getChildren().remove(ch);
            return !current.isEndOfWord() && current.getChildren().isEmpty();
        }

        return false;
    }

    /**
     * Clears all data from the Trie.
     */
    public void clear() {
        lock.writeLock().lock();
        try {
            root.getChildren().clear();
            wordCount = 0;
            log.info("Trie cleared");
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Gets the total number of words in the Trie.
     *
     * @return The word count
     */
    public long getWordCount() {
        return wordCount;
    }

    /**
     * Gets the root node of the Trie.
     *
     * @return The root TrieNode
     */
    public TrieNode getRoot() {
        return root;
    }
}
