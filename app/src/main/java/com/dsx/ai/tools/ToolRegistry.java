package com.dsx.ai.tools;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The list of actions Lisa may take, and the gate in front of them.
 *
 * <p>The gate is the point of this class: a sensitive or destructive tool is never executed until a confirmer
 * approves that specific call with its arguments. Refusal is a normal outcome and is reported as one, so nothing
 * is silently done or silently dropped.
 */
public final class ToolRegistry {

    /** Asked before a sensitive or destructive call. Returning false means the owner said no. */
    public interface Confirmer {
        boolean confirm(RyxoTool tool, Map<String, Object> args);
    }

    /** The outcome of one call, including the case where it was refused. */
    public static final class Result {
        public final boolean ran;
        public final boolean refused;
        public final String message;

        Result(boolean ran, boolean refused, String message) {
            this.ran = ran;
            this.refused = refused;
            this.message = message;
        }
    }

    private final Map<String, RyxoTool> tools = new LinkedHashMap<>();

    public void register(RyxoTool tool) {
        tools.put(tool.id(), tool);
    }

    public List<RyxoTool> all() {
        return new ArrayList<>(tools.values());
    }

    public RyxoTool get(String id) {
        return tools.get(id);
    }

    /** A short catalogue of what Lisa can do, for the model to choose from. */
    public String catalogue() {
        StringBuilder b = new StringBuilder();
        for (RyxoTool t : tools.values()) {
            b.append(t.id()).append(" - ").append(t.description()).append(" [").append(t.sensitivity()).append("]");
            List<RyxoTool.Param> params = t.parameters();
            if (!params.isEmpty()) {
                b.append(" (");
                for (int i = 0; i < params.size(); i++) {
                    RyxoTool.Param p = params.get(i);
                    if (i > 0) b.append(", ");
                    b.append(p.name).append(p.required ? "" : "?");
                }
                b.append(")");
            }
            b.append('\n');
        }
        return b.toString();
    }

    /**
     * Runs one tool. A sensitive or destructive tool needs the confirmer's yes for this call; without it the tool
     * does not run and the result says it was refused rather than pretending it succeeded.
     */
    public Result execute(String id, Map<String, Object> args, Confirmer confirmer) {
        RyxoTool tool = tools.get(id);
        if (tool == null) return new Result(false, false, "There is no tool called " + id + ".");
        Map<String, Object> safeArgs = args == null ? new LinkedHashMap<>() : args;

        List<String> missing = new ArrayList<>();
        for (RyxoTool.Param p : tool.parameters()) {
            if (p.required && (safeArgs.get(p.name) == null || String.valueOf(safeArgs.get(p.name)).isBlank())) {
                missing.add(p.name);
            }
        }
        if (!missing.isEmpty()) {
            return new Result(false, false, tool.id() + " needs " + String.join(", ", missing) + ".");
        }

        if (tool.sensitivity() != RyxoTool.Sensitivity.SAFE) {
            boolean yes = confirmer != null && confirmer.confirm(tool, safeArgs);
            if (!yes) {
                return new Result(false, true, tool.id() + " was not run: it needs your confirmation first.");
            }
        }

        try {
            return new Result(true, false, tool.run(safeArgs));
        } catch (Exception e) {
            return new Result(false, false, tool.id() + " failed: " + e.getMessage());
        }
    }
}
