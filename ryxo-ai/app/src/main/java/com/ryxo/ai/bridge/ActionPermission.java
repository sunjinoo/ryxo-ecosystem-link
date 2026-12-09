package com.ryxo.ai.bridge;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One decision per action, bound to that action, its target and its arguments.
 *
 * <p>A pairing session is transport, not authority. It used to be that once a pair was in Full, any control line was
 * answered "allowed", including an action id this build does not publish; the only thing that stopped it was the
 * Desktop's own gate, which is the wrong side of the wire to be holding the decision. Here, every control line is a
 * fresh decision:
 *
 * <ul>
 *   <li>the id must be one of the closed set the contract publishes, or it is refused as {@code unknown-action};</li>
 *   <li>the target must be present, because the AI sends a target the Desktop itself published and never an argument
 *       vector, a path or a program name of its own invention, or it is refused as {@code target-not-published};</li>
 *   <li>the person's yes must be for this action, this target and these arguments, and it is spent by the action it
 *       authorised, so a second action in the same session is a second decision.</li>
 * </ul>
 */
public final class ActionPermission {

    /** The closed set of action ids, from section 13 of the integration contract. */
    public static final List<String> ACTIONS = Arrays.asList(
            "open-app", "open-game", "media-play", "media-pause", "media-next", "open-url", "open-file");

    public static final String UNKNOWN_ACTION = "unknown-action";
    public static final String TARGET_NOT_PUBLISHED = "target-not-published";
    public static final String NEEDS_CONFIRMATION = "needs-confirmation";
    public static final String ALLOWED = "allowed";

    /** How the action arrived. Typed commands ask the person first; a spoken command does not stop to ask. */
    public static final String TYPED = "typed";
    public static final String SPOKEN = "spoken";

    private final Set<String> granted = new LinkedHashSet<String>();

    public static boolean published(String action) {
        return action != null && ACTIONS.contains(action.trim().toLowerCase(Locale.ROOT));
    }

    /** The person's yes for exactly this action. It covers nothing else and it is spent when it is used. */
    public void grant(String action, String target, String args) {
        if (!published(action) || isBlank(target)) return;
        granted.add(key(action, target, args));
    }

    /**
     * The decision for one control line.
     *
     * <p>{@code source} is how the command arrived, and it decides one thing only: whether the person is asked first. A
     * typed command needs their yes for this action, this target and these arguments; a spoken command is allowed
     * without that step. The source never widens what may run: an id this build does not publish and a target that is
     * not there are refused whichever way the command came in. Voice is a shortcut past the question, never past the
     * list.
     */
    public String decide(String action, String target, String args, boolean confirmedByPerson, String source) {
        String id = action == null ? "" : action.trim().toLowerCase(Locale.ROOT);
        if (!published(id)) return UNKNOWN_ACTION;
        if (isBlank(target)) return TARGET_NOT_PUBLISHED;
        if (SPOKEN.equals(source)) return ALLOWED;
        if (confirmedByPerson) grant(id, target, args);
        String key = key(id, target, args);
        if (!granted.remove(key)) return NEEDS_CONFIRMATION;
        return ALLOWED;
    }

    /** A typed command: the person's yes arriving with it is the only way it is allowed. */
    public String decide(String action, String target, String args, boolean confirmedByPerson) {
        return decide(action, target, args, confirmedByPerson, TYPED);
    }

    /** The source a control line names, as one of the two, with anything unrecognised treated as typed. */
    public static String source(String raw) {
        return raw != null && SPOKEN.equals(raw.trim().toLowerCase(Locale.ROOT)) ? SPOKEN : TYPED;
    }

    /** How many permissions are waiting, for a test to show that one action spends one permission. */
    public int waiting() { return granted.size(); }

    private static String key(String action, String target, String args) {
        return action + "\u0000" + target + "\u0000" + (args == null ? "" : args);
    }

    private static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }
}
