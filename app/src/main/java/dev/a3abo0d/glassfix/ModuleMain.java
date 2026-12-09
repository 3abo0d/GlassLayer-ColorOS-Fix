package dev.a3abo0d.glassfix;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.View;
import android.view.ViewParent;

import java.lang.reflect.Method;
import java.util.List;

import io.github.libxposed.api.XposedModule;

/**
 * GlassLayer ColorOS Fix v3.
 *
 * GlassLayer glasses the stock AOSP notification views, but ColorOS stacks its own layers on top:
 *  - NotificationBackgroundViewExtImp.draw(): swaps the stock row drawable for a ColorOS blur drawable
 *    and draws a flat "musk" fill on group children;
 *  - NotificationOverlayBackgroundView: a separate View that draws blur / tinted gray / musk colour;
 *  - group header background (blur or solid ColorDrawable) + header mask colour;
 *  - custom card backgrounds (oplusMcsBg).
 * Each switch below removes one of those layers. Flip a flag and rebuild if something looks wrong.
 */
public class ModuleMain extends XposedModule {
    static final String TAG = "GlassFix";
    static final String SYSTEMUI = "com.android.systemui";

    // ---- switches ----
    static final boolean KILL_ROW_BLUR_SWAP = true;     // row uses stock drawable (GlassLayer controls it)
    static final boolean KILL_GROUP_CHILD_FILL = true;  // no flat fill on rows inside a group
    static final boolean KILL_OVERLAY_VIEW = true;      // no NotificationOverlayBackgroundView drawing
    static final boolean KILL_GROUP_HEADER_BG = true;   // transparent group header + no header mask
    static final boolean KILL_CUSTOM_CARD_BG = true;    // no oplusMcsBg custom card background
    static final boolean PLAIN_VOLUME_PANEL_BG = true;  // volume panel background = plain rounded GradientDrawable (what GlassLayer can glass)

    static final String EXT = "com.oplus.systemui.statusbar.notification.row.NotificationBackgroundViewExtImp";
    static final String OVERLAY = "com.oplus.systemui.notification.row.overlay.NotificationOverlayBackgroundView";
    static final String CHILDREN_EXT = "com.oplus.systemui.statusbar.notification.stack.NotificationChildrenContainerExtImp";

    private Method getBgView;
    private Method isChildInGroup;

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!SYSTEMUI.equals(param.getPackageName())) return;
        ClassLoader cl = param.getClassLoader();
        log(Log.INFO, TAG, "GlassLayer ColorOS Fix v3 loading into SystemUI");

        if (KILL_ROW_BLUR_SWAP) {
            tryHook(cl, EXT, "noColorized", chain -> Boolean.FALSE);
        }
        if (KILL_GROUP_CHILD_FILL) {
            tryHook(cl, EXT, "getStackedNotificationMuskColor", chain -> {
                if (isGroupChild(chain.getThisObject())) return 0;
                return chain.proceed();
            });
        }
        if (KILL_OVERLAY_VIEW) {
            tryHook(cl, OVERLAY, "onDraw", chain -> null);
        }
        if (KILL_GROUP_HEADER_BG) {
            tryHook(cl, CHILDREN_EXT, "getHeaderBgDrawable", chain -> new ColorDrawable(Color.TRANSPARENT));
            tryHook(cl, CHILDREN_EXT, "getStackedNotificationMaskColor", chain -> 0);
        }
        if (KILL_CUSTOM_CARD_BG) {
            tryHook(cl, EXT, "setOplusMcsBg", chain -> null);
        }
        if (PLAIN_VOLUME_PANEL_BG) {
            // getVolumePanelBackground(Context, boolean blur, View, int, float cornerRadius)
            tryHook(cl, "com.oplus.systemui.volume.utils.VolumeBlurManager", "getVolumePanelBackground", chain -> {
                float r = 0f;
                try {
                    List<Object> a = chain.getArgs();
                    r = ((Number) a.get(4)).floatValue();
                } catch (Throwable ignored) {
                }
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.RECTANGLE);
                g.setColor(0x59000000);
                g.setCornerRadius(r);
                return g;
            });
        }
    }

    private void tryHook(ClassLoader cl, String cls, String method, Hooker hooker) {
        try {
            Class<?> c = Class.forName(cls, false, cl);
            Method target = null;
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(method) && !m.isBridge() && !m.isSynthetic()) {
                    target = m;
                    break;
                }
            }
            if (target == null) {
                log(Log.ERROR, TAG, "method not found: " + cls + "#" + method);
                return;
            }
            hook(target).intercept(hooker);
            log(Log.INFO, TAG, "hooked " + cls.substring(cls.lastIndexOf('.') + 1) + "#" + method);
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "failed to hook " + cls + "#" + method, t);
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
