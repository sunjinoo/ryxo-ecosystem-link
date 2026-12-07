# Packaging

Two profiles per platform:

- **lite** - only the JDK modules this application uses (`java.base`, `java.desktop`, `java.logging`, `java.net.http`,
  `java.management`, `java.sql`, `java.naming`, `java.xml`, `java.prefs`, `java.scripting`, `jdk.crypto.ec`,
  `jdk.unsupported`, `jdk.zipfs`, `jdk.management`, `jdk.localedata`) plus the three JavaFX jars the UI loads.
- **full** - the same image plus `jdk.jshell` and `jdk.compiler`, and the JavaFX media and web jars, for people who
  write plugins against the SDK.

Each image is a zip containing `runtime/` (a jlink runtime), `lib/` (the app jar, JavaFX jars and the OSHI/JNA
libraries), `bin/` (a launcher that uses the bundled runtime, never the machine's Java) and `sdk/`.

`build-linux.sh` was run in this project's environment: both zips were built, and the lite image was unpacked and
started under Xvfb to confirm it launches from its own runtime.

`build-windows.sh` is written and **unverified**: there is no Windows machine here. It stops with an explanation if
`WIN_JDK` does not point at Windows jmods, rather than producing a broken artifact.

Checksums in `dist/SHA256SUMS.txt` and `dist/manifest.json` are computed from the files actually written.
`site/build.py` reads that manifest, so the website lists only artifacts that exist.
