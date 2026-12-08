package dev.a3abo0d.glassfix;

import android.util.Log;
import android.view.View;
import android.view.ViewParent;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;

/**
 * ColorOS draws notification backgrounds in NotificationBackgroundViewExtImp.draw():
 *  1. for normal notifications it swaps the stock drawable for its own blur drawable
 *     (ViewBlurProxy.getBlurDrawable), so GlassLayer (which edits the stock drawable) is painted over;
 *  2. for rows inside a group it additionally does canvas.drawColor(stackedNotificationMuskColor).
 * We force the stock-drawable path (the one ColorOS already uses for colorized notifications)
 * and drop the flat fill on group children.
 */
public class ModuleMain extends XposedModule {
    static final String TAG = "GlassFix";
    static final String SYSTEMUI = "com.android.systemui";
    static final String EXT = "com.oplus.systemui.statusbar.notification.row.NotificationBackgroundViewExtImp";

    private Method getBgView;      // NotificationBackgroundViewExt.getBgView()
    private Method isChildInGroup; // ExpandableNotificationRow.isChildInGroup()

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!SYSTEMUI.equals(param.getPackageName())) return;
        ClassLoader cl = param.getClassLoader();

        Class<?> ext;
        try {
            ext = Class.forName(EXT, false, cl);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "ColorOS NotificationBackgroundViewExtImp not found - nothing hooked", t);
            return;
        }

        // 1) never take the ColorOS blur-drawable branch in draw()
        try {
            Method m = ext.getDeclaredMethod("noColorized");
            hook(m).intercept(chain -> Boolean.FALSE);
            log(Log.INFO, TAG, "hooked noColorized()");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "failed to hook noColorized()", t);
        }

        // 2) no flat canvas.drawColor() on rows that are children of a group
        try {
            Method m = ext.getDeclaredMethod("getStackedNotificationMuskColor");
            hook(m).intercept(chain -> {
                if (isGroupChild(chain.getThisObject())) return 0;
                return chain.proceed();
            });
            log(Log.INFO, TAG, "hooked getStackedNotificationMuskColor()");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "failed to hook getStackedNotificationMuskColor()", t);
        }
    }

    private boolean isGroupChild(Object extObj) {
        try {
            if (getBgView == null) {
                for (Class<?> c = extObj.getClass(); c != null && getBgView == null; c = c.getSuperclass()) {
                    try {
                        Method m = c.getDeclaredMethod("getBgView");
                        m.setAccessible(true);
                        getBgView = m;
                    } catch (NoSuchMethodException ignored) {
                    }
                }
            }
            if (getBgView == null) return false;
            View bg = (View) getBgView.invoke(extObj);
            ViewParent p = bg == null ? null : bg.getParent();
            if (p == null) return false;
            if (isChildInGroup == null) {
                Method m = p.getClass().getMethod("isChildInGroup");
                m.setAccessible(true);
                isChildInGroup = m;
            }
            return Boolean.TRUE.equals(isChildInGroup.invoke(p));
        } catch (Throwable t) {
            return false;
        }
    }
}
