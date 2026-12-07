package com.hyperstatus;

import android.content.Context;
import android.os.VibrationEffect;
import android.os.Vibrator;

public class Haptics {
    public static void buzz(Context ctx, long[] pattern) {
        try {
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createWaveform(pattern, -1));
        } catch (Throwable ignored) {}
    }
}
