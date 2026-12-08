package com.dsx.ai.tools;

import java.util.List;
import java.util.Map;

/**
 * One action Lisa may take inside RYXO.
 *
 * <p>A tool never runs an operating system command. It names an action the application itself performs, states
 * what it needs, and says how sensitive it is. Sensitive and destructive tools do not run until the owner has
 * confirmed that exact call.
 */
public interface RyxoTool {

    enum Sensitivity {
        /** Reads or navigates. Runs without asking. */
        SAFE,
        /** Changes something the owner can see. Asks first. */
        SENSITIVE,
        /** Removes data or cannot be undone. Asks first, and the confirmation names the target. */
        DESTRUCTIVE
    }

    /** One parameter the tool accepts. */
    final class Param {
        public final String name;
        public final String description;
        public final boolean required;

        public Param(String name, String description, boolean required) {
            this.name = name;
            this.description = description;
            this.required = required;
        }
    }

    String id();

    String description();

    List<Param> parameters();

    Sensitivity sensitivity();

    /** Runs the action. Throws with a human-readable message when the arguments are wrong or the action fails. */
    String run(Map<String, Object> args) throws Exception;
}
