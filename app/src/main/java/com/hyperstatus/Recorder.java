package com.hyperstatus;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import de.robv.android.xposed.XposedBridge;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 录音：保存到 Recordings/HyperRecorder（通过 MediaStore）。 */
public class Recorder {
    private static final String TAG = "HyperRecord: ";
    private static boolean recording = false;
    private static MediaRecorder rec;
    private static ParcelFileDescriptor pfd;
    private static Uri uri;

    public static synchronized void toggle(Context ctx) {
        if (recording) stop(ctx); else start(ctx);
    }

    private static void start(Context ctx) {
        ContentResolver cr = ctx.getContentResolver();
        Uri u = null;
        ParcelFileDescriptor p = null;
        MediaRecorder r = null;
        try {
            String name = "Rec_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                    .format(new Date()) + ".m4a";
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4");
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, "Recordings/HyperRecorder");
            cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
            u = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cv);
            if (u == null) throw new IllegalStateException("insert returned null");
            p = cr.openFileDescriptor(u, "w");
            if (p == null) throw new IllegalStateException("open returned null");
            r = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(ctx) : new MediaRecorder();
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioEncodingBitRate(128000);
            r.setAudioSamplingRate(44100);
            r.setOutputFile(p.getFileDescriptor());
            r.prepare();
            r.start();
            rec = r;
            pfd = p;
            uri = u;
            recording = true;
            XposedBridge.log(TAG + "recording started: " + name);
            Haptics.buzz(ctx, new long[]{0, 60});
        } catch (Throwable t) {
            XposedBridge.log(TAG + "start failed " + t);
            try { if (r != null) r.release(); } catch (Throwable ignored) {}
            try { if (p != null) p.close(); } catch (Throwable ignored) {}
            try { if (u != null) cr.delete(u, null, null); } catch (Throwable ignored) {}
            recording = false;
            Haptics.buzz(ctx, new long[]{0, 300});
        }
    }

    private static void stop(Context ctx) {
        ContentResolver cr = ctx.getContentResolver();
        boolean ok = true;
        try { rec.stop(); } catch (Throwable t) {
            ok = false;
            XposedBridge.log(TAG + "stop failed " + t);
        }
        try { rec.release(); } catch (Throwable ignored) {}
        try { pfd.close(); } catch (Throwable ignored) {}
        try {
            if (ok) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
                cr.update(uri, cv, null, null);
            } else {
                cr.delete(uri, null, null);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "finalize failed " + t);
        }
        XposedBridge.log(TAG + "recording stopped, saved=" + ok);
        rec = null;
        pfd = null;
        uri = null;
        recording = false;
        Haptics.buzz(ctx, new long[]{0, 60, 80, 60});
    }
}
