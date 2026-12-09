package com.dsx.tools;

import com.dsx.integration.ActionListener;
import com.dsx.integration.AiLink;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The desktop half of an end-to-end run, with a window on the other side: pairs, binds the listener, publishes
 * listen_port, and then stays alive so the AI window can drive one action through it.
 *
 * <p>Usage: DesktopPeer &lt;ai-port&gt; &lt;record.json&gt; &lt;seconds&gt; &lt;inbound-log&gt;
 */
public final class DesktopPeer {
    public static void main(String[] a) throws Exception {
        int port = Integer.parseInt(a[0]);
        String record = Files.readString(Path.of(a[1]), StandardCharsets.UTF_8).trim();
        int seconds = Integer.parseInt(a[2]);
        Path log = Path.of(a[3]);
        Files.deleteIfExists(log);
        String token = AiLink.sessionToken();
        ActionListener listener = ActionListener.start("infinity", record, token, log);
        if (listener == null) {
            System.out.println("listener=failed");
            return;
        }
        System.out.println("listen_port=" + listener.port());
        try (AiLink.Session s = AiLink.Session.open(port, "infinity", record, token, listener.port())) {
            System.out.println("pair ok=" + s.answer.ok + " state=" + s.answer.state + " reason=" + s.answer.reason
                    + " control=" + s.answer.control + " edition=" + s.answer.edition
                    + " build=" + s.answer.build + " audit=" + s.answer.audit);
            long end = System.currentTimeMillis() + seconds * 1000L;
            int printed = 0;
            while (System.currentTimeMillis() < end) {
                Thread.sleep(500);
                if (Files.exists(log)) {
                    java.util.List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
                    for (; printed < lines.size(); printed++) System.out.println("INBOUND " + lines.get(printed));
                }
            }
            System.out.println("connections=" + listener.connections());
        } finally {
            listener.close();
        }
    }
}
