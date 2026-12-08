package com.dsx.pkg;

import java.nio.file.Path;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;

/**
 * The check a package goes through before anything in it is used.
 *
 * <p>A package is only worth trusting if the app can say what it checked. Each step below is recorded with its outcome,
 * so the interface can show the chain rather than a single word: which publisher keys this build trusts, whether the
 * signature over the manifest matches one of them, whether the payload decrypts with this installation's key, whether
 * every component still matches the size and hash the manifest names, and whether the package targets this version and
 * platform. The first failing step is the refusal, and its own words are what the user is shown.
 */
public final class LaunchHandshake {

    /** One link in the chain. */
    public static final class Step {
        public final String name;
        public boolean ok;
        public final String detail;

        Step(String name, boolean ok, String detail) {
            this.name = name;
            this.ok = ok;
            this.detail = detail;
        }
    }

    /** The whole chain, and the package it was about when it passed. */
    public static final class Result {
        public boolean ok;
        public final List<Step> steps = new ArrayList<>();
        public String packageId = "";
        public String name = "";
        public String publisher = "";
        public int components;
        /** The opened package when the chain passed, so a caller installs what was verified rather than opening it again. */
        public RyxoPackage pkg;
        /** The reason the chain stopped, when it did. */
        public PackageException.Reason reason;
        public String refusal = "";

        Result(boolean ok) { this.ok = ok; }

        public String summary() {
            if (!ok) return "Refused: " + refusal;
            return name + " " + packageId + " by " + publisher + " · " + components
                    + (components == 1 ? " component verified" : " components verified");
        }
    }

    private LaunchHandshake() { }

    /** Runs the chain. Never throws: a refusal is a result with the failing step named. */
    public static Result verify(Path packageFile, List<PublicKey> trustedPublishers, KeyProvider keys,
                                String appVersion, String platform) {
        Result result = new Result(false);

        if (trustedPublishers == null || trustedPublishers.isEmpty()) {
            result.steps.add(new Step("Trusted publisher keys", false,
                    "this build carries no trusted publisher key"));
            result.refusal = "This build carries no trusted publisher key, so it cannot tell an official package from "
                    + "any other. Nothing was opened.";
            result.reason = PackageException.Reason.UNKNOWN_PUBLISHER;
            return result;
        }
        result.steps.add(new Step("Trusted publisher keys", true,
                trustedPublishers.size() + (trustedPublishers.size() == 1 ? " key" : " keys")));

        RyxoPackage pkg;
        try {
            pkg = RyxoPackage.open(packageFile, trustedPublishers, keys, appVersion, platform);
        } catch (PackageException e) {
            String step = e.reason == PackageException.Reason.UNKNOWN_PUBLISHER
                    || e.reason == PackageException.Reason.UNSIGNED
                    || e.reason == PackageException.Reason.BAD_SIGNATURE
                    ? "Signature" : e.reason == PackageException.Reason.WRONG_KEY
                    ? "Payload" : e.reason == PackageException.Reason.TAMPERED
                    ? "Component hashes" : e.reason == PackageException.Reason.INCOMPATIBLE
                    ? "Compatibility" : "Package";
            result.steps.add(new Step(step, false, e.reason.message));
            result.refusal = e.reason.message;
            result.reason = e.reason;
            return result;
        }

        result.steps.add(new Step("Signature", true, "signed by a trusted publisher key"));
        result.steps.add(new Step("Payload", true, "decrypted with this installation's key"));

        int checked = 0;
        for (RyxoPackage.Component c : pkg.components()) {
            if (pkg.file(c.id) == null && pkg.path(c.id) == null) {
                if (c.required) {
                    result.steps.add(new Step("Component hashes", false, "a required component is missing: " + c.id));
                    result.refusal = PackageException.Reason.TAMPERED.message;
                    return result;
                }
                continue;
            }
            checked++;
        }
        result.steps.add(new Step("Component hashes", true, checked + (checked == 1 ? " component" : " components")));
        result.steps.add(new Step("Compatibility", true, "this build and platform"));

        result.packageId = pkg.packageId();
        result.name = pkg.name();
        result.publisher = pkg.publisherName();
        result.components = checked;
        result.pkg = pkg;
        result.ok = true;
        return result;
    }
}
