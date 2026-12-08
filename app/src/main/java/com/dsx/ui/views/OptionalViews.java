package com.dsx.ui.views;

import com.dsx.ui.AppContext;
import com.dsx.ui.Shell;
import com.dsx.ui.View;

/**
 * Builds a page that an edition may not carry.
 *
 * <p>The class is looked up by name instead of referenced directly, so a build that cuts the page out of the jar
 * still compiles and still starts: the lookup simply finds nothing. That is what lets an edition leave a page out
 * of the package itself rather than shipping it switched off.
 */
public final class OptionalViews {

    private OptionalViews() { }

    /** The page, or null when this build does not carry it. */
    public static View create(String className, AppContext ctx, Shell shell) {
        try {
            Class<?> c = Class.forName(className);
            return (View) c.getConstructor(AppContext.class, Shell.class).newInstance(ctx, shell);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException broken) {
            com.dsx.core.Log.error("page " + className + " could not be built", broken);
            return null;
        }
    }
}
