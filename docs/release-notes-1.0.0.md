# RYXO Desktop 1.0.0 - release notes

## What ships

Three editions, one package each: Lite, Max and Infinity. One version number, 1.0.0, in the application, the
packages and the manifest.

## The AI link

The Integration Manager pairs with RYXO AI on the same machine, over loopback, one request and one answer, and shows
the state the AI app answers with its own words.

- **Lite cannot connect at all.** It carries no Integration Manager and no client class, so it never sends a request.
  That is stronger than the contract's `desktop-has-no-integration` answer, which no shipped Lite build can reach.
- **Full integration is Infinity with Infinity, and needs a signed build record whose key the AI side has pinned.**
  Without the pin the pair is a session, and the AI says so with its own reason.
- **This build sends no machine actions.** It connects and reads the answer; it does not open apps, control a player
  or run anything on an instruction. The design for that is agreed and written down in the contract; it is not built.

## The ecosystem link

Desktop and AI both carry the same linking code, and each writes one entry of its own into a shared link folder; neither
writes into the other's folder. An entry is encrypted, so a file written by one app cannot be opened by another, and a
tampered entry is refused rather than trusted. The Integration Manager shows what the shared folder says, and says so
plainly when there is no linked app yet.

## Known gaps in 1.0.0

- Machine actions from the AI to the desktop: designed, not built. A linked pair recognises each other and the desktop
  reads the AI's answer; no action crosses over, and the AI pages do not come back while linked.
- Full integration needs the AI side to pin this desktop's build key in a build it ships. It has not, so the pair gets a
  session rather than Full, and the AI says why in its own words.
- A portable Desktop install has no link with an AI install in the standard place.
- Import and export are proved by tests for themes, per-element compositions, widgets and icons. Skins are chosen from
  the built-in library and are not exported as files.
