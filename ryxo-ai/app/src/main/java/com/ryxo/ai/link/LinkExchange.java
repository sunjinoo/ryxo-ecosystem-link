package com.ryxo.ai.link;

/**
 * Shared files between two linked apps.
 *
 * <p>A separate seam on purpose. Holding the same code proves membership; the contract's next revision adds an
 * exchange that ties a specific pair together, and it fills this interface without touching the code source, the
 * envelope or the reader. Until that revision lands, the installed exchange is {@link None}, so the app offers no
 * shared-file surface at all.
 *
 * <p>What this seam needs from the revision, so the shape can be filled rather than guessed: the folder or socket the
 * files travel through and who creates it; the name and format of a shared file; how a file is addressed to one pair
 * rather than any holder of the code; how a receiver knows the sender is the peer it thinks it is; what happens to a
 * file when the code rotates; and what the person is shown before a file is placed or accepted.
 */
public interface LinkExchange {

    /** Whether this build can place or accept a shared file at all. */
    boolean available();

    /** One sentence naming what the exchange would use, for the Link view and the log. */
    String where();

    /** The shipped state until the contract revision names the exchange. */
    LinkExchange NONE = new LinkExchange() {
        @Override public boolean available() { return false; }

        @Override public String where() {
            return "no shared exchange: the contract's pair-exchange revision has not arrived";
        }
    };
}
