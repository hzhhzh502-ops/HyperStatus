package com.hyperstatus;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class LockRecordHook implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if ("android".equals(lpparam.packageName)) {
            KeyDetector.hook(lpparam);
        } else if ("com.android.systemui".equals(lpparam.packageName)) {
            RecordService.hook();
        }
    }
}
