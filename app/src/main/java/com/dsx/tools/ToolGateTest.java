package com.dsx.tools;

import com.dsx.ai.tools.RyxoTool;
import com.dsx.ai.tools.ToolRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Proves the confirmation gate: a destructive tool must not run without a yes, and must run with one. */
public final class ToolGateTest {

    static int runs = 0;

    public static void main(String[] args) {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new RyxoTool() {
            @Override public String id() { return "delete_everything"; }
            @Override public String description() { return "test tool"; }
            @Override public List<Param> parameters() { return List.of(new Param("target", "what to delete", true)); }
            @Override public Sensitivity sensitivity() { return Sensitivity.DESTRUCTIVE; }
            @Override public String run(Map<String, Object> a) { runs++; return "deleted " + a.get("target"); }
        });
        reg.register(new RyxoTool() {
            @Override public String id() { return "peek"; }
            @Override public String description() { return "safe test tool"; }
            @Override public List<Param> parameters() { return List.of(); }
            @Override public Sensitivity sensitivity() { return Sensitivity.SAFE; }
            @Override public String run(Map<String, Object> a) { runs++; return "peeked"; }
        });

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("target", "the chat history");

        check("destructive without confirmation is refused",
                reg.execute("delete_everything", target, (t, a) -> false).refused && runs == 0);
        check("destructive with confirmation runs",
                reg.execute("delete_everything", target, (t, a) -> true).ran && runs == 1);
        check("safe tool runs without asking",
                reg.execute("peek", Map.of(), null).ran && runs == 2);
        check("missing argument is reported, not run",
                !reg.execute("delete_everything", Map.of(), (t, a) -> true).ran && runs == 2);
        check("unknown tool is reported, not run",
                !reg.execute("format_disk", Map.of(), (t, a) -> true).ran && runs == 2);
        check("catalogue lists what exists", reg.catalogue().contains("delete_everything"));
        System.out.println(runs == 2 ? "ALL PASS" : "FAIL");
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }
}
