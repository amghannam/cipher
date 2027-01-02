package com.cipher.crypto;

/**
 * Reasons why a passphrase cannot protect a new container.
 */
public enum PassphraseProblem {

    /**
     * The passphrase has fewer than {@value PassphrasePolicy#MINIMUM_LENGTH} characters.
     */
    TOO_SHORT,

    /**
     * The passphrase has more than {@value PassphrasePolicy#MAXIMUM_LENGTH} characters.
     */
    TOO_LONG,

    /**
     * The passphrase consists of little more than repetitions, sequences, and common words.
     */
    PREDICTABLE
}
