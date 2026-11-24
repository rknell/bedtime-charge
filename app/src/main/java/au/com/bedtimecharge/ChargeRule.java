package au.com.bedtimecharge;

final class ChargeRule {
    private ChargeRule() {}

    static boolean requiresPower(int minute, int start, int end, boolean plugged,
            long now, long overrideUntil) {
        return !plugged && now >= overrideUntil && withinSchedule(minute, start, end);
    }

    static boolean withinSchedule(int minute, int start, int end) {
        if (start == end) {
            return false;
        }
        if (end > start) {
            return minute >= start && minute < end;
        }
        return minute >= start || minute < end;
    }
}
