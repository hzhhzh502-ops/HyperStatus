package com.hyperstatus;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.PowerManager;
import android.os.UserHandle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.view.KeyEvent;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 锁屏/息屏时双击音量下 -> 开始录音，再双击 -> 停止。
 * 系统框架(android)里检测按键，系统界面(SystemUI)里负责录音。
 */
public class LockRecordHook implements IXposedHookLoadPackage {
    private static final String TAG = "HyperRecord: ";
    private static final String ACTION_TOGGLE = "com.hyperstatus.action.TOGGLE_RECORD";
    private static final String PERMISSION = "android.permission.DEVICE_POWER"; // 只有系统能发
    private static final long DOUBLE_GAP_MS = 500;

    // system_server 侧
    private static long lastVolDownAt = 0;
    private static long lastKeyTime = -1;
    private static int lastKeyCode = -1;

    // SystemUI 侧
    private static boolean receiverRegistered = false;
    private static final Object LOCK = new Object();
    private static boolean recording = false;
    private static MediaRecorder recorder;
    private static ParcelFileDescriptor pfd;
    private static Uri outUri;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if ("android".equals(lpparam.packageName)) {
            hookSystemServer(lpparam);
        } else if ("com.android.systemui".equals(lpparam.packageName)) {
            hookSystemUi();
        }
    }

    // ---------------- system_server：检测双击音量下 ----------------

    private void hookSystemServer(XC_LoadPackage.LoadPackageParam lpparam) {
        XposedBridge.log(TAG + "loaded in system framework");
        XC_MethodHook hook = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    if (param.args.length == 0 || !(param.args[0] instanceof KeyEvent)) return;
                    onKey(param.thisObject, (KeyEvent) param.args[0]);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "key error " + t);
                }
            }
        };
        String[] classes = {
                "com.android.server.policy.PhoneWindowManager",
                "com.android.server.policy.MiuiPhoneWindowManager"
        };
        for (String name : classes) {
            try {
                Class<?> c = XposedHelpers.findClass(name, lpparam.classLoader);
                int n = XposedBridge.hookAllMethods(c, "interceptKeyBeforeQueueing", hook).size();
                XposedBridge.log(TAG + "hooked " + name + " methods=" + n);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "hook skip " + name + ": " + t);
            }
        }
    }

    private static synchronized void onKey(Object pwm, KeyEvent ev) {
        if (ev.getAction() != KeyEvent.ACTION_DOWN || ev.getRepeatCount() != 0) return;
        long t = ev.getEventTime();
        int code = ev.getKeyCode();
        if (t == lastKeyTime && code == lastKeyCode) return; // 去重（父子类都被钩到时）
        lastKeyTime = t;
        lastKeyCode = code;

        if (code != KeyEvent.KEYCODE_VOLUME_DOWN) {
            lastVolDownAt = 0;
            return;
        }
        if (lastVolDownAt > 0 && (t - lastVolDownAt) <= DOUBLE_GAP_MS) {
            lastVolDownAt = 0;
            Context ctx = (Context) XposedHelpers.getObjectField(pwm, "mContext");
            if (isLockedOrScreenOff(pwm, ctx)) {
                XposedBridge.log(TAG + "double volume-down on lockscreen");
                sendToggle(ctx);
            }
        } else {
            lastVolDownAt = t;
        }
    }

    private static boolean isLockedOrScreenOff(Object pwm, Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return true; // 息屏
            Object kd = XposedHelpers.getObjectField(pwm, "mKeyguardDelegate");
            if (kd == null) return false;
            Object showing = XposedHelpers.callMethod(kd, "isShowing");
            return showing instanceof Boolean && (Boolean) showing;
        } catch (Throwable t) {
            XposedBridge.log(TAG + "lock check failed " + t);
            return false;
        }
    }

    private static void sendToggle(final Context ctx) {
       