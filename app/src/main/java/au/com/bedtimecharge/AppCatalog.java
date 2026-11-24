package au.com.bedtimecharge;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.telecom.TelecomManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class AppCatalog {
    static final class App {
        final String packageName;
        final String label;

        App(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
        }
    }

    private final Context context;

    AppCatalog(Context context) {
        this.context = context;
    }

    List<App> selectableApps() {
        PackageManager manager = context.getPackageManager();
        Set<String> protectedApps = new HashSet<>();
        protectedApps.add(context.getPackageName());
        protectedApps.addAll(Arrays.asList("android", "com.android.settings", "com.android.systemui",
                "com.android.phone", "com.android.server.telecom", "com.android.emergency",
                "com.google.android.apps.safetyhub"));
        addMatches(protectedApps, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        addMatches(protectedApps, new Intent(Intent.ACTION_DIAL, Uri.parse("tel:")));
        TelecomManager telecom = context.getSystemService(TelecomManager.class);
        if (telecom != null) {
            protectedApps.add(telecom.getDefaultDialerPackage());
            if (Build.VERSION.SDK_INT >= 29) {
                protectedApps.add(telecom.getSystemDialerPackage());
            }
        }

        Map<String, App> apps = new LinkedHashMap<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo item : manager.queryIntentActivities(launcher, 0)) {
            String packageName = item.activityInfo.packageName;
            String label = item.loadLabel(manager).toString();
            if (!protectedApps.contains(packageName) && !isMedicalApp(packageName, label)) {
                apps.putIfAbsent(packageName, new App(packageName, label));
            }
        }
        List<App> sorted = new ArrayList<>(apps.values());
        sorted.sort(Comparator.comparing(app -> app.label, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    private void addMatches(Set<String> packages, Intent intent) {
        for (ResolveInfo item : context.getPackageManager().queryIntentActivities(intent, 0)) {
            packages.add(item.activityInfo.packageName);
        }
    }

    static boolean isMedicalApp(String packageName, String label) {
        String identity = (packageName + " " + label).toLowerCase(Locale.ROOT);
        return identity.contains("dexcom") || identity.contains("omnipod") || identity.contains("insulet")
                || identity.contains("nightscout") || identity.contains("xdrip")
                || identity.contains("androidaps") || identity.contains("librelink")
                || identity.contains("freestyle libre");
    }
}
