package com.hyperstatus;

import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.os.UserHandle;
import android.view.KeyEvent;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** system_server 内：检测锁屏/息屏时双击音量下。 */
public class KeyDetector {
    private static final String TAG = "HyperRecord: ";
    private static final long GAP_MS = 500;
    private static long lastDownAt = 0;
    private static long lastTime = -1;
    private static int lastCode = -1;

    public static void hook(XC_LoadPackage.LoadPackageParam lp) {
        XposedBridge.log(TAG + "loaded in system framework");
        XC_MethodHook h = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    if (p.args.length > 0 && p.args[0] instanceof KeyEvent) {
                        onKey(p.thisObject, (KeyEvent) p.args[0]);
                    }
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "key error " + t);
                }
            }
        };
        String[] names = {
                "com.android.server.policy.PhoneWindowManager",
                "com.android.server.policy.MiuiPhoneWindowManager"};
        for (String n : names) {
            try {
                Class<?> c = XposedHelpers.findClass(n, lp.classLoader);
                int k = XposedBridge.hookAllMethods(c, "interceptKeyBeforeQueueing", h).size();
                XposedBridge.log(TAG + "hooked " + n + " methods=" + k);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "skip " + n + ": " + t);
            }
        }
    }

    private static synchronized void onKey(Object pwm, KeyEvent ev) {
        if (ev.getAction() != KeyEvent.ACTION_DOWN || ev.getRepeatCount() != 0) return;
        long t = ev.getEventTime();
        int code = ev.getKeyCode();
        if (t == lastTime && code == lastCode) return;
        lastTime = t;
        lastCode = code;
        if (code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            lastDownAt = 0;
            return;
        }
        if (lastDownAt > 0 && t - lastDownAt <= GAP_MS) {
            lastDownAt = 0;
            Context ctx = (Context) XposedHelpers.getObjectField(pwm, "mContext");
            if (isLocked(pwm, ctx)) {
                XposedBridge.log(TAG + "double volume-down on lockscreen");
                send(ctx);
            }
        } else {
            lastDownAt = t;
        }
    }

    private static boolean isLocked(Object pwm, Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return true;
            Object kd = XposedHelpers.getObjectField(pwm, "mKeyguardDelegate");
            if (kd == null) return false;
            Object r = XposedHelpers.callMethod(kd, "isShowing");
            return r instanceof Boolean && (Boolean) r;
        } catch (Throwable t) {
            XposedBridge.log(TAG + "lock check failed " + t);
            return false;
        }
    }

    private static void send(final Context ctx) {
        new Thread(() -> {
            try {
                Intent i = new Intent(RecordService.ACTION);
                i.setPackage("com.android.systemui");
                i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
                ctx.sendBroadcastAsUser(i, UserHandle.ALL);
                XposedBridge.log(TAG + "toggle broadcast sent");
            } catch (Throwable t) {
                XposedBridge.log(TAG + "broadcast failed " + t);
            }
        }).start();
    }
}
