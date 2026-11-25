package au.com.bedtimecharge;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class ChargeSettings {
    private static final int MAX_ATTEMPTS = 5;
    private static final int RETRY_DELAY_MS = 30_000;

    enum PinResult { ACCEPTED, INCORRECT, WAIT }

    final SharedPreferences preferences;
    private final int bootCount;

    ChargeSettings(Context context) {
        preferences = context.getSharedPreferences("bedtime_charge", Context.MODE_PRIVATE);
        bootCount = Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    }

    int start() {
        return preferences.getInt("start", 22 * 60);
    }

    int end() {
        return preferences.getInt("end", 7 * 60);
    }

    void saveTime(boolean isStart, int minute) {
        preferences.edit().putInt(isStart ? "start" : "end", minute).apply();
    }

    Set<String> selectedApps() {
        return preferences.getStringSet("apps", Collections.emptySet());
    }

    void saveApps(Set<String> packages) {
        preferences.edit().putStringSet("apps", packages).apply();
    }

    long overrideUntil() {
        if (preferences.getInt("override_boot", -2) != bootCount) {
            return 0;
        }
        return preferences.getLong("override_until", 0);
    }

    void startOverrideUntilScheduleEnd() {
        long duration = ChargeRule.millisUntilScheduleEnd(ZonedDateTime.now(), start(), end());
        if (duration > 0) {
            startOverride(duration);
        }
    }

    void startOverride(long durationMillis) {
        preferences.edit()
                .putInt("override_boot", bootCount)
                .putLong("override_until", SystemClock.elapsedRealtime() + durationMillis)
                .apply();
    }

    boolean hasPin() {
        return preferences.contains("pin_hash");
    }

    void savePin(char[] pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        preferences.edit()
                .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("pin_hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
                .remove("override_until")
                .remove("retry_at")
                .remove("attempts")
                .apply();
    }

    PinResult checkPin(char[] pin) {
        long now = SystemClock.elapsedRealtime();
        boolean sameBoot = preferences.getInt("attempt_boot", -2) == bootCount;
        boolean waiting = sameBoot && now < preferences.getLong("retry_at", 0);
        try {
            if (waiting) {
                return PinResult.WAIT;
            }
            if (hasPin()) {
                byte[] salt = Base64.decode(preferences.getString("pin_salt", ""), Base64.NO_WRAP);
                byte[] expected = Base64.decode(preferences.getString("pin_hash", ""), Base64.NO_WRAP);
                if (MessageDigest.isEqual(expected, hash(pin, salt))) {
                    preferences.edit().remove("attempts").remove("retry_at").apply();
                    return PinResult.ACCEPTED;
                }
            }
            int attempts = sameBoot ? preferences.getInt("attempts", 0) + 1 : 1;
            SharedPreferences.Editor editor = preferences.edit().putInt("attempt_boot", bootCount);
            if (attempts >= MAX_ATTEMPTS) {
                editor.remove("attempts").putLong("retry_at", now + RETRY_DELAY_MS).apply();
                return PinResult.WAIT;
            }
            editor.putInt("attempts", attempts).remove("retry_at").apply();
            return PinResult.INCORRECT;
        } finally {
            Arrays.fill(pin, '\0');
        }
    }

    private static byte[] hash(char[] pin, byte[] salt) {
        PBEKeySpec key = new PBEKeySpec(pin, salt, 210_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(key).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PIN hashing unavailable", e);
        } finally {
            key.clearPassword();
        }
    }
}
