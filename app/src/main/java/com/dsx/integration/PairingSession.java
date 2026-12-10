package com.dsx.integration;

import java.nio.file.Path;

/**
 * One pairing with the AI app: the token the AI is given and the listener that holds that same token.
 *
 * <p>The two halves have to agree, or the pair succeeds and no action can ever arrive. The interface used to mint a
 * token for the inbound listener and then pair on its action path with a fresh 12-hex nonce and no listen port, so the
 * AI was handed a session the desktop's own listener had never heard of; the linked engine paired with no port at all
 * and minted a token nothing was listening for. Both paths now take the identity from one place.
 */
public final class PairingSession implements AutoCloseable {

    private final String edition;
    private final String recordJson;
    private final Path audit;
    private String token;
    private ActionListener listener;

    public PairingSession(String edition, String recordJson, Path audit) {
        this.edition = edition;
        this.recordJson = recordJson;
        this.audit = audit;
    }

    /** The token the AI is given. It is minted once, so every line of this pairing names the same session. */
    public String token() {
        if (token == null) token = AiLink.sessionToken();
        return token;
    }

    /** Starts the inbound listener if it is not running, and answers the port the AI should send actions to, or -1. */
    public int ensureListener() {
        if (listener == null) listener = ActionListener.start(edition, recordJson, token(), audit);
        return port();
    }

    /** The port the listener is on, or -1 when none could be bound. */
    public int port() {
        return listener == null ? -1 : listener.port();
    }

    /** True while an inbound port is open for this pairing. */
    public boolean listening() {
        return port() > 0;
    }

    @Override
    public void close() {
        if (listener != null) {
            listener.close();
            listener = null;
        }
    }
}
