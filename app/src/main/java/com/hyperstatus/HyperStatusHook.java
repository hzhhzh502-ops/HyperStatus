package com.hyperstatus;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class HyperStatusHook implements IXposedHookLoadPackage {
    private static final String AUTHORITY = "com.hyperstatus.config";
    private static volatile long cacheAt = 0;
    private static volatile boolean masterEnabled = false;
    private static volatile boolean providerOk = false;
    private static volatile Set<String> targets = new HashSet<>();

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if ("com.hyperstatus".equals(lpparam.packageName)
                || "com.android.systemui".equals(lpparam.packageName)) return;
        try {
            XposedBridge.hookAllMethods(Activity.class, "onResume", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    Activity activity = (Activity) param.thisObject;
                    if (activity == null || activity.isFinishing()) return;
                    if (!isTarget(activity)) return;
                    XposedBridge.log("HyperStatus: apply to " + activity.getPackageName());
                    activity.getWindow().getDecorView().post(() -> applyImmersive(activity.getWindow()));
                }
            });
        } catch (Throwable t) {
            XposedBridge.log("HyperStatus: hook failed " + t);
        }
    }

    private static boolean isTarget(Activity a) {
        long now = System.currentTimeMillis();
        if (now - cacheAt > 2500) {
            try {
                Bundle b = a.getContentResolver().call(
                        android.net.Uri.parse("content://" + AUTHORITY), "get_config", null, null);
                if (b != null) {
                    masterEnabled = b.getBoolean("enabled", false);
                    ArrayList<String> list = b.getStringArrayList("packages");
                    targets = new HashSet<>(list == null ? new ArrayList<>() : list);
                    providerOk = true;
                    cacheAt = now;
                } else {
                    providerOk = false;
                }
            } catch (Throwable t) {
                providerOk = false;
                XposedBridge.log("HyperStatus: provider read failed " + t);
            }
        }
        // 读不到配置时（Android 11+ 包可见性限制），以 LSPosed 作用域为准：作用域内的应用都生效
        if (!providerOk) return true;
        return masterEnabled && targets.contains(a.getPackageName());
    }

    private static void applyImmersive(Window window) {
        if (window == null) return;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                WindowInsetsController c = window.getInsetsController();
                if (c != null) {
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.statusBars());
                }
            } else {
                View decor = window.getDecorView();
                decor.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN |
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        } catch (Throwable t) {
            XposedBridge.log("HyperStatus: immersive apply failed " + t);
        }
    }
}
