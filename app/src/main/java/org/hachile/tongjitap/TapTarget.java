package org.hachile.tongjitap;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Only a user-selected, launchable application can receive a sequence. */
final class TapTarget {
    final String name;
    final String label;

    private TapTarget(ApplicationInfo app, PackageManager manager) {
        name = app.packageName;
        label = app.loadLabel(manager).toString();
    }

    static boolean allowed(String name, int flags) {
        if (name == null || name.isEmpty() || name.equals(BuildConfig.APPLICATION_ID)
                || name.equals("org.hachile.tongjitap.preview")
                || name.equals("com.tencent.mm") || name.startsWith("com.tencent.mm.")
                || name.equals("com.tencent.wework")) return false;
        return (flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0;
    }

    static TapTarget resolve(Context context, String name) {
        if (name.isEmpty()) return null;
        PackageManager manager = context.getPackageManager();
        try {
            ApplicationInfo app = manager.getApplicationInfo(name, 0);
            if (!allowed(name, app.flags) || !app.enabled || manager.getLaunchIntentForPackage(name) == null) return null;
            return new TapTarget(app, manager);
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            return null;
        }
    }

    static List<TapTarget> installed(Context context) {
        PackageManager manager = context.getPackageManager();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<TapTarget> targets = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo entry : manager.queryIntentActivities(launcher, 0)) {
            ApplicationInfo app = entry.activityInfo.applicationInfo;
            if (allowed(app.packageName, app.flags) && seen.add(app.packageName)) targets.add(new TapTarget(app, manager));
        }
        Collator order = Collator.getInstance();
        targets.sort((a, b) -> order.compare(a.label, b.label));
        return targets;
    }
}
