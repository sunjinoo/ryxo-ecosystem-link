package com.dsx.pkg;

/** A package that RYXO refuses, with the reason stated rather than a generic failure. */
public final class PackageException extends Exception {

    public enum Reason {
        NOT_A_PACKAGE("This file is not an RYXO package."),
        BAD_FORMAT("The package structure is not one this build understands."),
        BAD_MANIFEST("The package manifest is missing or unreadable."),
        UNSIGNED("The package carries no signature."),
        UNKNOWN_PUBLISHER("The package was not signed by an RYXO publisher key."),
        BAD_SIGNATURE("The package signature does not match its manifest."),
        TAMPERED("The package contents do not match the manifest."),
        WRONG_KEY("The package cannot be decrypted with this installation's key."),
        INCOMPATIBLE("The package targets a version or platform this build does not support."),
        IO("The package could not be read.");

        public final String message;

        Reason(String message) { this.message = message; }
    }

    public final Reason reason;

    public PackageException(Reason reason) {
        super(reason.message);
        this.reason = reason;
    }

    public PackageException(Reason reason, Throwable cause) {
        super(reason.message, cause);
        this.reason = reason;
    }
}
