package au.com.bedtimecharge;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MainActivity extends Activity {
    private ChargeSettings settings;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        settings = new ChargeSettings(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Screen.BACKGROUND);
        LinearLayout page = Screen.column(this, 24);
        scroll.addView(page);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        setContentView(scroll);

        Screen.add(page, Screen.text(this, "Bedtime Charge", 34, Screen.TEXT, true), 18);
        Screen.add(page, Screen.text(this,
                "Selected apps need power during bedtime hours.", 17, Screen.MUTED, false), 6);
        LinearLayout schedule = Screen.column(this, 16);
        schedule.setBackground(Screen.rounded(this, Screen.PANEL));
        Screen.add(schedule, Screen.text(this, "Nightly schedule", 20, Screen.TEXT, true), 0);
        Screen.add(schedule, Screen.button(this, "Start  ·  " + formatTime(settings.start()), false,
                v -> authorise(() -> chooseTime(true))), 8);
        Screen.add(schedule, Screen.button(this, "End  ·  " + formatTime(settings.end()), false,
                v -> authorise(() -> chooseTime(false))), 6);
        Screen.add(page, schedule, 24);

        int count = 0;
        Set<String> selected = settings.selectedApps();
        for (AppCatalog.App app : new AppCatalog(this).selectableApps()) {
            if (selected.contains(app.packageName)) {
                count++;
            }
        }
        Screen.add(page, Screen.button(this, "Choose apps  ·  " + count + " selected", false,
                v -> authorise(this::chooseApps)), 16);
        Screen.add(page, Screen.text(this,
                "Choose entertainment apps only. Phone, Dexcom and Omnipod are excluded.",
                15, Screen.MUTED, false), 8);
        Screen.add(page, Screen.button(this, settings.hasPin() ? "Change parent PIN" : "Set parent PIN",
                !settings.hasPin(), v -> {
                    if (settings.hasPin()) {
                        authorise(() -> setPin(null));
                    } else {
                        setPin(null);
                    }
                }), 20);

        boolean enabled = accessibilityEnabled();
        boolean canDraw = Settings.canDrawOverlays(this);
        boolean ready = enabled && canDraw && settings.hasPin() && count > 0;
        String status;
        if (!enabled) {
            status = "Accessibility is off";
        } else if (!canDraw) {
            status = "Display over other apps is off";
        } else if (!ready) {
            status = "Setup incomplete";
        } else {
            status = "Bedtime schedule enabled";
        }
        Screen.add(page, Screen.text(this, status, 17, ready ? Screen.GREEN : Screen.MUTED, true), 24);
        Screen.add(page, Screen.button(this, "Accessibility settings", !enabled && settings.hasPin(),
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), 8);
        Screen.add(page, Screen.button(this, "Display over other apps", enabled && !canDraw,
                v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.fromParts("package", getPackageName(), null)))), 8);
    }

    private boolean accessibilityEnabled() {
        ComponentName service = new ComponentName(this, ChargeService.class);
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info :
                manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (service.equals(ComponentName.unflattenFromString(info.getId()))) {
                return true;
            }
        }
        return false;
    }

    private String formatTime(int minute) {
        Calendar clock = Calendar.getInstance();
        clock.set(Calendar.HOUR_OF_DAY, minute / 60);
        clock.set(Calendar.MINUTE, minute % 60);
        return DateFormat.getTimeFormat(this).format(clock.getTime());
    }

    private void chooseTime(boolean start) {
        int minute = start ? settings.start() : settings.end();
        TimePickerDialog picker = new TimePickerDialog(this, (view, hour, minutes) -> {
            int newMinute = hour * 60 + minutes;
            if (newMinute == (start ? settings.end() : settings.start())) {
                new AlertDialog.Builder(this).setMessage("Start and end times must be different.")
                        .setPositiveButton("OK", (dialog, which) -> chooseTime(start)).show();
                return;
            }
            settings.saveTime(start, newMinute);
            render();
        }, minute / 60, minute % 60, DateFormat.is24HourFormat(this));
        picker.setTitle(start ? "Start time" : "End time");
        picker.show();
    }

    private void chooseApps() {
        List<AppCatalog.App> apps = new AppCatalog(this).selectableApps();
        Set<String> selected = new HashSet<>(settings.selectedApps());
        CharSequence[] labels = new CharSequence[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).label;
            checked[i] = selected.contains(apps.get(i).packageName);
        }
        new AlertDialog.Builder(this).setTitle("Choose entertainment apps")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    String packageName = apps.get(which).packageName;
                    if (isChecked) {
                        selected.add(packageName);
                    } else {
                        selected.remove(packageName);
                    }
                })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    settings.saveApps(selected);
                    render();
                }).show();
    }

    private void authorise(Runnable action) {
        if (!settings.hasPin()) {
            setPin(action);
            return;
        }
        LinearLayout fields = Screen.column(this, 24);
        EditText pin = pinField("Parent PIN");
        fields.addView(pin);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Enter parent PIN").setView(fields)
                .setNegativeButton("Cancel", null).setPositiveButton("Continue", null).create();
        showPinDialog(dialog, pin);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (pin.length() < 4) {
                pin.setError("Use 4 to 8 digits.");
                return;
            }
            ChargeSettings.PinResult result = settings.checkPin(readPin(pin));
            pin.setText("");
            switch (result) {
                case ACCEPTED:
                    dialog.dismiss();
                    action.run();
                    break;
                case INCORRECT:
                    pin.setError(getString(R.string.pin_incorrect));
                    break;
                case WAIT:
                    pin.setError(getString(R.string.pin_retry));
                    break;
            }
        });
    }

    private void setPin(Runnable afterSave) {
        LinearLayout fields = Screen.column(this, 24);
        EditText pin = pinField("New PIN (4 to 8 digits)");
        EditText confirmation = pinField("Confirm PIN");
        fields.addView(pin);
        fields.addView(confirmation);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Set parent PIN").setView(fields)
                .setNegativeButton("Cancel", null).setPositiveButton("Save PIN", null).create();
        showPinDialog(dialog, pin);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            char[] first = readPin(pin);
            char[] second = readPin(confirmation);
            try {
                if (first.length < 4) {
                    pin.setError("Use 4 to 8 digits.");
                } else if (!Arrays.equals(first, second)) {
                    confirmation.setError("PINs do not match.");
                } else {
                    settings.savePin(first);
                    dialog.dismiss();
                    render();
                    if (afterSave != null) {
                        afterSave.run();
                    }
                }
            } finally {
                Arrays.fill(first, '\0');
                Arrays.fill(second, '\0');
            }
        });
    }

    private EditText pinField(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setSingleLine();
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        field.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO);
        return field;
    }

    private void showPinDialog(AlertDialog dialog, EditText field) {
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        field.requestFocus();
        dialog.show();
    }

    private static char[] readPin(EditText field) {
        Editable text = field.getText();
        char[] pin = new char[text.length()];
        text.getChars(0, text.length(), pin, 0);
        return pin;
    }
}
