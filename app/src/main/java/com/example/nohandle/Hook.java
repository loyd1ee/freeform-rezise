package com.example.nohandle;

import android.view.View;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

/**
 * Hides the top handle of floating windows in SystemUI (WM Shell).
 * Class/field names verified against the SystemUI.apk of the user's ROM (Android 17).
 * Alpha 0 / skipped drawing keeps the touch area, so the window can still be dragged.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String P = "com.android.wm.shell.";

    @Override
    public void handleLoadPackage(LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        ClassLoader cl = lpp.classLoader;

        // 1) Desktop/freeform app handle: AppHandleViewHolder.captionHandle (HandleImageButton)
        Class<?> holder = XposedHelpers.findClassIfExists(P + "windowdecor.viewholder.AppHandleViewHolder", cl);
        if (holder != null) {
            XC_MethodHook hideHandle = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object v = XposedHelpers.getObjectField(p.thisObject, "captionHandle");
                        if (v instanceof View) ((View) v).setAlpha(0f);
                    } catch (Throwable t) { XposedBridge.log("NoHandle: " + t); }
                }
            };
            XposedBridge.hookAllConstructors(holder, hideHandle);
            XposedBridge.hookAllMethods(holder, "bindData", hideHandle);
            XposedBridge.hookAllMethods(holder, "setTaskFocusState", hideHandle);
            XposedBridge.log("NoHandle: hooked AppHandleViewHolder");
        } else XposedBridge.log("NoHandle: AppHandleViewHolder not found");

        // Stop the fade animation from making the handle visible again.
        Class<?> anim = XposedHelpers.findClassIfExists(P + "windowdecor.viewholder.AppHandleAnimator", cl);
        if (anim != null) {
            XposedBridge.hookAllMethods(anim, "animateCaptionHandleAlpha", XC_MethodReplacement.DO_NOTHING);
        }

        // The handle view itself, in case it is created elsewhere.
        Class<?> btn = XposedHelpers.findClassIfExists(P + "windowdecor.HandleImageButton", cl);
        if (btn != null) {
            XposedBridge.hookAllConstructors(btn, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    ((View) p.thisObject).setAlpha(0f);
                }
            });
        }

        // 2) Bubble-bar expanded window handle (if your floating window is a bubble)
        Class<?> bubbleHandle = XposedHelpers.findClassIfExists(P + "bubbles.bar.BubbleBarHandleView", cl);
        if (bubbleHandle != null) {
            XposedBridge.hookAllMethods(bubbleHandle, "onDraw", XC_MethodReplacement.DO_NOTHING);
            XposedBridge.log("NoHandle: hooked BubbleBarHandleView");
        }
    }
}
