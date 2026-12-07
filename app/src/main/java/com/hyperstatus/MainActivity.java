package com.hyperstatus;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private final Set<String> selected = new HashSet<>();
    private LinearLayout list;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(Config.PREFS, MODE_PRIVATE);
        selected.addAll(Config.packages(this));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 24, 20, 16);

        TextView title = new TextView(this);
        title.setText("HyperStatus");
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("勾选需要沉浸式隐藏顶部状态栏的应用。设置保存后，强制停止并重新打开目标应用。");
        desc.setTextSize(14);
        desc.setPadding(0, 12, 0, 16);
        root.addView(desc);

        Button all = new Button(this);
        all.setText(prefs.getBoolean(Config.KEY_ENABLED, true) ? "模块总开关：开启" : "模块总开关：关闭");
        all.setOnClickListener(v -> {
            boolean next = !prefs.getBoolean(Config.KEY_ENABLED, true);
            prefs.edit().putBoolean(Config.KEY_ENABLED, next).apply();
            all.setText(next ? "模块总开关：开启" : "模块总开关：关闭");
        });
        root.addView(all);

        Button save = new Button(this);
        save.setText("保存应用选择");
        save.setOnClickListener(v -> {
            prefs.edit().putStringSet(Config.KEY_PACKAGES, new HashSet<>(selected)).apply();
            android.widget.Toast.makeText(this, "已保存。请在 LSPosed 中勾选目标应用作用域并重启目标应用。", android.widget.Toast.LENGTH_LONG).show();
        });
        root.addView(save);

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        populateApps();
    }

    private void populateApps() {
        PackageManager pm = getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN, null);
        launcher.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ApplicationInfo> apps = new ArrayList<>();
        for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            if (ri.activityInfo != null) {
                try { apps.add(pm.getApplicationInfo(ri.activityInfo.packageName, 0)); }
                catch (Exception ignored) {}
            }
        }
        Collections.sort(apps, Comparator.comparing(a -> pm.getApplicationLabel(a).toString().toLowerCase()));
        Set<String> seen = new HashSet<>();
        for (ApplicationInfo app : apps) {
            if (!seen.add(app.packageName) || app.packageName.equals(getPackageName())) continue;
            CheckBox cb = new CheckBox(this);
            cb.setText(pm.getApplicationLabel(app) + "\n" + app.packageName);
            cb.setTextSize(14);
            cb.setPadding(0, 7, 0, 7);
            cb.setChecked(selected.contains(app.packageName));
            cb.setOnCheckedChangeListener((button, checked) -> {
                if (checked) selected.add(app.packageName); else selected.remove(app.packageName);
            });
            list.addView(cb);
        }
    }
}
