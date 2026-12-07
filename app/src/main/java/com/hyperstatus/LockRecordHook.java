package com.hyperstatus;

import android.app.KeyguardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 在系统界面(SystemUI)中检测锁屏双击，并开始/停止录音。 */
public class LockRecordHook implements IXposedHookLoadPackage {
    private static final String TAG = "HyperRecord: ";
    private static final long TAP_MAX_MS = 250;     // 单次点击最长按下时间
    private static final long DOUBLE_GAP_MS = 400;  // 两次点击最大间隔

    // 触摸状态
    private static boolean tracking = false;
    private static float downX, downY, lastTapX, lastTapY;
    private static long downAt = 0, lastTapAt = 0;
    private static long lastEventTime = -1;
    private static int lastAction = -1;

    // 录音状态
    private static final Object LOCK = new Object();
    private static boolean recording = false;
    private static MediaRecorder recorder;
    private static ParcelFileDescriptor pfd;
    private static Uri outUri;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName)) return;
        XposedBridge.log(TAG + "loaded in SystemUI");
        XC_MethodHook hook = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    onTouch((View) param.thisObject, (MotionEvent) param.args[0]);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "touch error " + t);
                }
            }
        };
        try {
            XposedHelpers.findAndHookMethod(View.class, "dispatchPointerEvent", MotionEvent.class, hook);
            XposedBridge.log(TAG + "hooked View.dispatchPointerEvent");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "dispatchPointerEvent hook failed " + t);
            try {
                XposedHelpers.findAndHookMethod(android.view.ViewGroup.class, "dispatchTouchEvent", MotionEvent.class, hook);
                XposedBridge.log(TAG + "hooked ViewGroup.dispatchTouchEvent (fallback)");
            } catch (Throwable t2) {
                XposedBridge.log(TAG + "fallback hook failed " + t2);
            }
        }
    }

    private static synchronized void onTouch(View v, MotionEvent e) {
        int action = e.getActionMasked();
        long et = e.getEventTime();
        if (et == lastEventTime && action == lastAction) return; // 去重
        lastEventTime = et;
        lastAction = action;

        float slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                tracking = true;
                downX = e.getRawX();
                downY = e.getRawY();
                downAt = et;
                break;
            case MotionEvent.ACTION_MOVE:
                if (tracking && dist(e.getRawX(), e.getRawY(), downX, downY) > slop) {
                    tracking = false;
                    lastTapAt = 0;
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                lastTapAt = 0;
                break;
            case MotionEvent.ACTION_UP:
                if (!tracking) break;
                tracking = false;
                float x = e.getRawX(), y = e.getRawY();
                boolean isTap = (et - downAt) <= TAP_MAX_MS && dist(x, y, downX, downY) <= slop;
                if (!isTap) {
                    lastTapAt = 0;
                    break;
                }
                if (lastTapAt > 0 && (et - lastTapAt) <= DOUBLE_GAP_MS
                        && dist(x, y, lastTapX, lastTapY) <= slop * 6) {
                    lastTapAt = 0;
                    onDoubleTap(v.getContext());
                } else {
                    lastTapAt = et;
                    lastTapX = x;
                    lastTapY = y;
                }
                break;
            default:
                break;
        }
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private static void onDoubleTap(Context ctx) {
        KeyguardManager km = (KeyguardManager) ctx.getSyste