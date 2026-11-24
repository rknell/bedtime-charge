package au.com.bedtimecharge;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ChargeService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener = (prefs, key) -> {
        if ("apps".equals(key) || key == null) {
            updateTargets();
        }
        refresh();
    };
    private final BroadcastReceiver deviceEvents = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent event) {
            if (Intent.ACTION_PACKAGE_ADDED.equals(event.getAction())
                    || Intent.ACTION_PACKAGE_REMOVED.equals(event.getAction())
                    || Intent.ACTION_PACKAGE_CHANGED.equals(event.getAction())) {
                updateTargets();
            }
            refresh();
        }
    };

    private ChargeSettings settings;
    private Context overlayContext;
    private WindowManager windowManager;
    private KeyguardManager keyguard;
    private PowerManager powerManager;
    private Set<String> targets;
    private BlockScreen block;
    private String blockedPackage;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        settings = new ChargeSettings(this);
        Display display = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        Context displayContext = getApplicationContext().createDisplayContext(display);
        overlayContext = Build.VERSION.SDK_INT >= 30
                ? displayContext.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                : displayContext;
        windowManager = overlayContext.getSystemService(WindowManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        powerManager = getSystemService(PowerManager.class);
        updateTargets();
        settings.preferences.registerOnSharedPreferenceChangeListener(preferenceListener);
        IntentFilter device = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        device.addAction(Intent.ACTION_SCREEN_ON);
        device.addAction(Intent.ACTION_SCREEN_OFF);
        device.addAction(Intent.ACTION_USER_PRESENT);
        device.addAction(Intent.ACTION_TIME_TICK);
        device.addAction(Intent.ACTION_TIME_CHANGED);
        device.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        IntentFilter packages = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(deviceEvents, device, Context.RECEIVER_NOT_EXPORTED);
            registerReceiver(deviceEvents, packages, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(deviceEvents, device);
            registerReceiver(deviceEvents, packages);
        }
        refresh();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        refresh();
    }

    @Override
    public void onInterrupt() {
        hideBlock();
    }

    @Override
    public void onDestroy() {
        if (settings != null) {
            unregisterReceiver(deviceEvents);
            settings.preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        }
        handler.removeCallbacks(refresh);
        hideBlock();
        super.onDestroy();
    }

    private void updateTargets() {
        targets = new HashSet<>();
        Set<String> selected = settings.selectedApps();
        if (selected.isEmpty()) {
            return;
        }
        for (AppCatalog.App app : new AppCatalog(this).selectableApps()) {
            if (selected.contains(app.packageName)) {
                targets.add(app.packageName);
            }
        }
    }

    private void refresh() {
        if (settings == null) {
            return;
        }
        handler.removeCallbacks(refresh);

        long now = SystemClock.elapsedRealtime();
        long overrideUntil = settings.overrideUntil();
        if (overrideUntil > now) {
            handler.postDelayed(refresh, overrideUntil - now);
        }

        LocalTime time = LocalTime.now();
        int minute = time.getHour() * 60 + time.getMinute();
        if (targets.isEmpty() || !settings.hasPin() || !Settings.canDrawOverlays(this) || !powerManager.isInteractive()
                || keyguard.isKeyguardLocked()
                || !ChargeRule.requiresPower(minute, settings.start(), settings.end(),
                        isPluggedIn(), now, overrideUntil)) {
            hideBlock();
            return;
        }

        String foreground = blockedForeground(getWindows());
        if (foreground == null) {
            hideBlock();
        } else if (!foreground.equals(blockedPackage)) {
            hideBlock();
            showBlock(foreground);
        }
    }

    private boolean isPluggedIn() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return battery == null || battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) != 0;
    }

    private String blockedForeground(List<AccessibilityWindowInfo> windows) {
        String foreground = null;
        String visibleApp = null;
        for (AccessibilityWindowInfo window : windows) {
            if (window.getType() == AccessibilityWindowInfo.TYPE_SYSTEM
                    && (window.isFocused() || window.isActive())) {
                return null;
            }
            if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) {
                continue;
            }
            // Use the window owner's package only. An unknown or second app keeps the screen clear.
            AccessibilityNodeInfo root = window.getRoot();
            if (root == null) {
                return null;
            }
            CharSequence owner = root.getPackageName();
            if (owner == null) {
                return null;
            }
            String name = owner.toString();
            if ((visibleApp != null && !visibleApp.equals(name)) || !targets.contains(name)) {
                return null;
            }
            visibleApp = name;
            if (window.isFocused() && !window.isInPictureInPictureMode()) {
                foreground = name;
            }
        }
        return foreground;
    }

    private void showBlock(String foreground) {
        BlockScreen screen = new BlockScreen(overlayContext, settings, this::goHome);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                // Application overlays sit below Android's status bar, notifications and call UI.
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.OPAQUE);
        if (Build.VERSION.SDK_INT >= 30) {
            params.setFitInsetsTypes(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            params.setFitInsetsIgnoringVisibility(true);
        }
        params.setTitle("Bedtime Charge");
        try {
            windowManager.addView(screen, params);
            block = screen;
            blockedPackage = foreground;
        } catch (WindowManager.BadTokenException ignored) {
            // Overlay permission can change between the permission check and addView.
        }
    }

    private void hideBlock() {
        if (block != null) {
            try {
                windowManager.removeViewImmediate(block);
            } catch (IllegalArgumentException ignored) {
                // Android can remove the window when overlay permission is revoked.
            }
            block = null;
            blockedPackage = null;
        }
    }

    private void goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME);
    }
}
