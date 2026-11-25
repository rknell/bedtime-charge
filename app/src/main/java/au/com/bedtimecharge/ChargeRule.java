package au.com.bedtimecharge;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

final class ChargeRule {
    private ChargeRule() {}

    static boolean requiresPower(int minute, int start, int end, boolean plugged,
            long now, long overrideUntil) {
        return !plugged && now >= overrideUntil && withinSchedule(minute, start, end);
    }

    static long millisUntilScheduleEnd(ZonedDateTime now, int start, int end) {
        int minute = now.getHour() * 60 + now.getMinute();
        if (!withinSchedule(minute, start, end)) {
            return 0;
        }

        LocalDate endDate = now.toLocalDate();
        if (start > end && minute >= start) {
            endDate = endDate.plusDays(1);
        }
        ZonedDateTime endTime = endDate.atTime(LocalTime.of(end / 60, end % 60)).atZone(now.getZone());
        if (!endTime.isAfter(now)) {
            endTime = endTime.withLaterOffsetAtOverlap();
        }
        return Math.max(0, Duration.between(now, endTime).toMillis());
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
