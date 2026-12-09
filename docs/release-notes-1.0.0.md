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

## Known gaps in 1.0.0

- Machine actions from the AI to the desktop: designed, not built.
- The encrypted link file between the two apps: spec agreed, not built.
- A portable Desktop install has no link with an AI install in the standard place.
