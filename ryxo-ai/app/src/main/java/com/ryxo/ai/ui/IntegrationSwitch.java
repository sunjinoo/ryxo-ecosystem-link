package com.ryxo.ai.ui;

import com.ryxo.ai.bridge.IntegrationBridge;
import com.ryxo.ai.core.Log;

import java.nio.file.Path;

/**
 * The person's switch for the desktop connection: turning it on starts the bridge listening on loopback, turning it
 * off closes it at once. Kept out of the panel so the effect can be tested without a window.
 */
public final class IntegrationSwitch {

    private IntegrationSwitch() { }

    /**
     * @return whether the bridge is listening after the call: true when it was already up, or came up; false when it
     *         was turned off, or when it could not open the port (another program holding it, usually).
     */
    public static boolean apply(boolean allow, Path auditDir, String aiEdition, boolean bridge, boolean control,
                                boolean voice) {
        if (!allow) {
            IntegrationBridge live = App.desktopBridge;
            App.desktopBridge = null;
            if (live != null) {
                live.close();
                Log.info("integration", "desktop bridge closed at the person's request");
            }
            return false;
        }
        if (App.desktopBridge != null) return true;
        try {
            App.desktopBridge = IntegrationBridge.start(auditDir, aiEdition, bridge, control, voice);
            // The answer and the voice the desktop may ask for, made of what the window already has.
            App.desktopBridge.setAssistant(new com.ryxo.ai.bridge.BridgeAssistant(App.chat, App.voice));
            // A pair that reaches full is the link: the window's own state follows it, so the two apps cannot disagree.
            App.desktopBridge.setPairedListener((state, edition) -> {
                if (App.settings == null) return;
                boolean full = "full".equals(state) || "assisted".equals(state);
                App.settings.set("linking.linked", full);
                if (full) {
                    App.settings.set("linking.peerEdition", edition == null ? "" : edition);
                    App.settings.set("linking.linkedAt", java.time.OffsetDateTime.now().toString());
                    // The pair writes the entry itself, so the other side's sync never waits for a page to be opened.
                    try {
                        com.ryxo.ai.link.EcosystemLink.write(com.ryxo.ai.link.EcosystemLink.SELF,
                                App.editions == null ? "infinity" : App.editions.activeId());
                    } catch (RuntimeException ignored) {
                        // A link that cannot be written must not change the pairing answer.
                    }
                }
            });
            return true;
        } catch (Exception e) {
            App.desktopBridge = null;
            Log.warn("integration", "the desktop bridge did not start: " + e.getMessage());
            return false;
        }
    }
}
