package com.hyperstatus;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public final class Config {
    public static final String PREFS = "hyperstatus";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_PACKAGES = "packages";
    private Config() {}

    public static boolean enabled(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true);
    }
    public static Set<String> packages(Context c) {
        return new HashSet<>(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getStringSet(KEY_PACKAGES, new HashSet<>()));
    }
}
