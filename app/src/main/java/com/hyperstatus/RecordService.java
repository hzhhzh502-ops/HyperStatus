package com.hyperstatus;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** SystemUI 内：接收系统框架发来的指令，开始/停止录音。 */
public class RecordService {
    public static final String ACTION = "com.hyperstatus.action.TOGGLE_RECORD";
    private static final String TAG = "HyperRecord: ";
    private static final String PERM = "android.permission.DEVICE_POWER"; // 只有系统能发
    private static boolean registered = false;

    public static void hook() {
        XposedBridge.log(TAG + "loaded in SystemUI");
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    register((Context) p.thisObject);
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "Application hook failed " + t);
        }
    }

    private static synchronized void register(final Context app) {
        if (registered) return;
        try {
            BroadcastReceiver r = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    XposedBridge.log(TAG + "toggle received in SystemUI");
                    new Thread(() -> Recorder.toggle(app)).start();
                }
            };
            IntentFilter f = new IntentFilter(ACTION);
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(r, f, PERM, null, Context.RECEIVER_EXPORTED);
            } else {
                app.registerReceiver(r, f, PERM, null);
            }
            registered = true;
            XposedBridge.log(TAG + "receiver registered in SystemUI");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "register failed " + t);
        }
    }
}
