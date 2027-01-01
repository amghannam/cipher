package com.cipher.crypto;

/**
 * Coarse ratings of how well a passphrase resists guessing.
 */
public enum PassphraseStrength {

    /**
     * Automated guessing would probably succeed.
     */
    WEAK("Weak", 0),

    /**
     * The passphrase resists casual guessing only.
     */
    FAIR("Fair", 30),

    /**
     * The passphrase makes automated guessing expensive.
     */
    GOOD("Good", 50),

    /**
     * The passphrase makes automated guessing impractical.
     */
    STRONG("Strong", 70);

    private final String displayName;
    private final int minimumBits;

    PassphraseStrength(String displayName, int minimumBits) {
        this.displayName = displayName;
        this.minimumBits = minimumBits;
    }

    /**
     * Returns the name to present to users.
     *
     * @return the rating name
     */
    public String displayName() {
        return displayName;
    }

    /**
     * Returns the rating for an amount of estimated entropy.
     *
     * @param bits the estimated entropy in bits
     * @return the highest rating whose threshold is met
     */
    static PassphraseStrength fromBits(double bits) {
        PassphraseStrength result = WEAK;
        for (PassphraseStrength candidate : values()) {
            if (bits >= candidate.minimumBits) {
                result = candidate;
            }
        }

        return result;
    }
}
