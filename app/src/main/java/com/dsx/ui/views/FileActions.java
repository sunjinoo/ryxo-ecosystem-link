package com.dsx.ui.views;

import javafx.scene.control.ButtonType;

import java.util.Optional;

/**
 * What a person's answer in the Files page means, kept out of the dialogs so every answer can be checked without a
 * display.
 *
 * <p>Cancel is the case that goes wrong quietly: a dialog dismissed with Escape or the close button answers with
 * nothing, and treating that as "rename it to what was already in the box" renames nothing but tells the person it did.
 * A blank answer is passed on rather than swallowed, so the model gets to say why a blank name is not a name.
 */
public final class FileActions {

    /** The three meanings of the Rename dialog's answer. */
    public enum RenameAsk { CANCELLED, UNCHANGED, RENAME }

    private FileActions() { }

    /** Reads the Rename dialog's answer. A cancel is not a rename, and the name left as it was is not one either. */
    public static RenameAsk readRenameAnswer(String oldName, Optional<String> answer) {
        if (answer == null || answer.isEmpty()) return RenameAsk.CANCELLED;
        String typed = answer.get() == null ? "" : answer.get().trim();
        if (typed.isEmpty()) return RenameAsk.RENAME;
        if (oldName != null && typed.equals(oldName)) return RenameAsk.UNCHANGED;
        return RenameAsk.RENAME;
    }

    /** True only when the person pressed the confirming button; a dismissed dialog deletes nothing. */
    public static boolean deleteConfirmed(Optional<ButtonType> answer) {
        return answer != null && answer.isPresent() && answer.get() == ButtonType.OK;
    }
}
