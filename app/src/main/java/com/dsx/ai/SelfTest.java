package com.dsx.ai;

import com.dsx.core.Settings;

/** Console check of the preset assistant's routing, run with: java -cp build/desktop-studio-x.jar com.dsx.ai.SelfTest */
public final class SelfTest {
    public static void main(String[] args) {
        Assistant a = new Assistant(new Settings(java.nio.file.Paths.get("/tmp/does-not-exist.json")));
        String[] qs = {"Suggest a theme", "How are my counters?", "How do I install a plugin?", "هل عندك ثيم مناسب؟", "what is the weather in Cairo"};
        for (String q : qs) {
            Assistant.Reply r = a.ask(q, new java.util.ArrayList<>());
            System.out.println("Q: " + q);
            System.out.println("   fromModel=" + r.fromModel + " error=" + r.error + " theme=" + r.suggestedTheme);
            System.out.println("   " + (r.text == null ? "-" : r.text.replace("\n", "\n   ")));
            System.out.println();
        }
    }
}
