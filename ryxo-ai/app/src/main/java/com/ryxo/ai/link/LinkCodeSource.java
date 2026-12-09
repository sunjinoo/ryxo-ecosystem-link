package com.ryxo.ai.link;

import java.util.Optional;

/**
 * Where this app's copy of the ecosystem linking code comes from.
 *
 * <p>The contract owns the file's format, its name, the folder it lives in and how it is encrypted. Nothing outside
 * this package may know any of those: the rest of the app asks this interface whether a code is present and, when one
 * is, hands the bytes to the handshake. Swapping the storage is therefore one class, and a wrong guess about the
 * format cannot spread.
 */
public interface LinkCodeSource {

    /**
     * The stored code, exactly as it is on disk, or empty when this app has none.
     *
     * <p>Never throws. A copy that is missing, unreadable or unreadable-because-encrypted is reported as absent,
     * because an app without a usable code must see nothing rather than a half-read value.
     */
    Optional<byte[]> read();

    /** A sentence naming where this app looked, for the Settings line and the audit log. No path secrets. */
    String where();
}
