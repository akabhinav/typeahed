package com.typeahead.model;

import lombok.Data;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents a node in the Trie data structure.
 *
 * Each node stores:
 * - References to child nodes
 * - Whether this node marks the end of a word
 * - The complete word if this is an end node
 * - Frequency count for ranking purposes
 *
 * Thread-safe implementation using ConcurrentHashMap for concurrent access.
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Data
public class TrieNode implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Map of character to child TrieNode.
     * Using ConcurrentHashMap for thread-safe operations.
     */
    private Map<Character, TrieNode> children;

    /**
     * Indicates if this node marks the end of a valid word.
     */
    private boolean isEndOfWord;

    /**
     * The complete word stored at this node (only if isEndOfWord is true).
     */
    private String word;

    /**
     * Frequency/popularity count of this word.
     * Higher frequency indicates more popular searches.
     */
    private long frequency;

    /**
     * Last updated timestamp (Unix epoch milliseconds).
     */
    private long lastUpdated;

    /**
     * Default constructor initializing a new TrieNode.
     */
    public TrieNode() {
        this.children = new ConcurrentHashMap<>();
        this.isEndOfWord = false;
        this.word = null;
        this.frequency = 0;
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * Constructor for creating a TrieNode with initial frequency.
     *
     * @param word The complete word
     * @param frequency Initial frequency count
     */
    public TrieNode(String word, long frequency) {
        this();
        this.word = word;
        this.frequency = frequency;
        this.isEndOfWord = true;
    }

    /**
     * Checks if this node has a child for the given character.
     *
     * @param ch The character to check
     * @return true if child exists, false otherwise
     */
    public boolean hasChild(char ch) {
        return children.containsKey(ch);
    }

    /**
     * Gets the child node for the given character.
     *
     * @param ch The character
     * @return The child TrieNode or null if not exists
     */
    public TrieNode getChild(char ch) {
        return children.get(ch);
    }

    /**
     * Adds or updates a child node for the given character.
     *
     * @param ch The character
     * @param node The TrieNode to add
     */
    public void putChild(char ch, TrieNode node) {
        children.put(ch, node);
    }

    /**
     * Increments the frequency count of this word.
     *
     * @param count The amount to increment by
     */
    public void incrementFrequency(long count) {
        this.frequency += count;
        this.lastUpdated = System.currentTimeMillis();
    }

    /**
     * Sets the frequency count of this word.
     *
     * @param frequency The new frequency count
     */
    public void setFrequency(long frequency) {
        this.frequency = frequency;
        this.lastUpdated = System.currentTimeMillis();
    }
}
