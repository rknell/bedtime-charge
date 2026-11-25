package au.com.bedtimecharge;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

@SuppressLint("ViewConstructor") // Created programmatically with the service callbacks.
final class BlockScreen extends ScrollView {
    private final ChargeSettings settings;
    private final Runnable goHome;
    private final LinearLayout panel;
    private final char[] pin = new char[8];
    private int length;

    BlockScreen(Context context, ChargeSettings settings, Runnable goHome) {
        super(context);
        this.settings = settings;
        this.goHome = goHome;
        setFillViewport(true);
        setBackgroundColor(Screen.BACKGROUND);
        setClickable(true);

        FrameLayout viewport = new FrameLayout(context);
        panel = Screen.column(context, 24);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams content = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        viewport.addView(panel, content);
        addView(viewport);
        showPrompt();
    }

    private void showPrompt() {
        clearPin();
        panel.removeAllViews();
        Screen.add(panel, centered("Plug in to keep watching", 30, Screen.TEXT, true), 0);
        Screen.add(panel, centered("This app needs charging power during bedtime hours.",
                17, Screen.MUTED, false), 10);
        Screen.add(panel, Screen.button(getContext(), "Go to Home", true, v -> goHome.run()), 28);
        Screen.add(panel, Screen.button(getContext(), "Parent PIN · Pause restriction", false,
                v -> showPin()), 10);
    }

    private void showPin() {
        Context context = getContext();
        panel.removeAllViews();
        Screen.add(panel, centered("Enter parent PIN", 25, Screen.TEXT, true), 0);
        TextView progress = centered("Enter 4 to 8 digits", 16, Screen.MUTED, false);
        progress.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Screen.add(panel, progress, 10);

        for (String labels : new String[]{"123", "456", "789", "‹0×"}) {
            LinearLayout row = new LinearLayout(context);
            for (char digit : labels.toCharArray()) {
                addKey(row, digit, progress);
            }
            Screen.add(panel, row, 6);
        }
        Screen.add(panel, Screen.button(context, "Continue", true, v -> submit(progress)), 16);
        Screen.add(panel, Screen.button(context, "Cancel", false, v -> showPrompt()), 8);
    }

    private void addKey(LinearLayout row, char digit, TextView progress) {
        View key = Screen.button(getContext(), String.valueOf(digit), false, view -> {
            if (digit == '×') {
                clearPin();
            } else if (digit == '‹' && length > 0) {
                pin[--length] = '\0';
            } else if (Character.isDigit(digit) && length < pin.length) {
                pin[length++] = digit;
            }
            progress.setText(length == 0 ? "Enter 4 to 8 digits" : String.valueOf(new char[length])
                    .replace('\0', '•'));
            progress.setContentDescription(getResources().getQuantityString(R.plurals.digits_entered, length, length));
        });
        if (digit == '×' || digit == '‹') {
            key.setContentDescription(digit == '×' ? "Clear PIN" : "Delete last digit");
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.setMarginEnd(Screen.dp(getContext(), 3));
        params.setMarginStart(Screen.dp(getContext(), 3));
        row.addView(key, params);
    }

    private void submit(TextView progress) {
        if (length < 4) {
            progress.setText(R.string.pin_too_short);
            progress.setContentDescription(null);
            return;
        }
        ChargeSettings.PinResult result = settings.checkPin(Arrays.copyOf(pin, length));
        clearPin();
        switch (result) {
            case ACCEPTED:
                showOverrideOptions();
                break;
            case INCORRECT:
                progress.setText(R.string.pin_incorrect);
                break;
            case WAIT:
                progress.setText(R.string.pin_retry);
                break;
        }
        progress.setContentDescription(null);
    }

    private void showOverrideOptions() {
        Context context = getContext();
        panel.removeAllViews();
        scrollTo(0, 0);
        Screen.add(panel, centered("Pause for how long?", 25, Screen.TEXT, true), 0);
        for (int minutes : new int[]{10, 30, 60, 120, 180, 300, 600}) {
            int hours = minutes / 60;
            String label = minutes < 60 ? minutes + " minutes"
                    : hours + (hours == 1 ? " hour" : " hours");
            Screen.add(panel, Screen.button(context, label, false,
                    v -> settings.startOverride(TimeUnit.MINUTES.toMillis(minutes))), 8);
        }
        Screen.add(panel, Screen.button(context, "Rest of the night", false,
                v -> settings.startOverrideUntilScheduleEnd()), 8);
        Screen.add(panel, Screen.button(context, "Cancel", false, v -> showPrompt()), 12);
    }

    private TextView centered(String label, int size, int color, boolean bold) {
        TextView view = Screen.text(getContext(), label, size, color, bold);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private void clearPin() {
        Arrays.fill(pin, '\0');
        length = 0;
    }

    @Override
    protected void onDetachedFromWindow() {
        clearPin();
        super.onDetachedFromWindow();
    }
}
