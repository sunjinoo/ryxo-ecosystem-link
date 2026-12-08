package com.dsx.pkg;

import javax.crypto.SecretKey;

/**
 * Where the key that protects installed package payloads comes from.
 *
 * The key is generated on the installation, never shipped and never universal. Where an operating system
 * keystore is available it belongs there; where none is available the implementation says so in plain words
 * instead of claiming protection it does not have.
 */
public interface KeyProvider {

    SecretKey key() throws PackageException;

    /** One sentence, shown to the user, saying exactly where the key lives and what that protects against. */
    String description();
}
