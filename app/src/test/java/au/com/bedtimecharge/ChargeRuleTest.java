package au.com.bedtimecharge;

import org.junit.Test;

import java.time.ZonedDateTime;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChargeRuleTest {
    private static final int BEDTIME = 22 * 60;
    private static final int MORNING = 7 * 60;

    @Test
    public void overnightWindowStartsAtBedtimeAndEndsAtMorning() {
        assertFalse(ChargeRule.withinSchedule(BEDTIME - 1, BEDTIME, MORNING));
        assertTrue(ChargeRule.withinSchedule(BEDTIME, BEDTIME, MORNING));
        assertTrue(ChargeRule.withinSchedule(0, BEDTIME, MORNING));
        assertTrue(ChargeRule.withinSchedule(MORNING - 1, BEDTIME, MORNING));
        assertFalse(ChargeRule.withinSchedule(MORNING, BEDTIME, MORNING));
    }

    @Test
    public void scheduleCanStayWithinOneDay() {
        assertFalse(ChargeRule.withinSchedule(60, 100, 200));
        assertTrue(ChargeRule.withinSchedule(100, 100, 200));
        assertFalse(ChargeRule.withinSchedule(200, 100, 200));
        assertFalse(ChargeRule.withinSchedule(100, 100, 100));
    }

    @Test
    public void chargingAndGraceAllowUseDuringBedtime() {
        assertFalse(ChargeRule.requiresPower(0, BEDTIME, MORNING, true, 101, 0));
        assertFalse(ChargeRule.requiresPower(0, BEDTIME, MORNING, false, 99, 100));
        assertTrue(ChargeRule.requiresPower(0, BEDTIME, MORNING, false, 100, 100));
        assertFalse(ChargeRule.requiresPower(MORNING, BEDTIME, MORNING, false, 101, 100));
    }

    @Test
    public void restOfNightEndsAtTheConfiguredMorningTime() {
        ZonedDateTime evening = ZonedDateTime.parse("2026-11-25T22:30:00+10:00[Australia/Brisbane]");
        assertEquals(TimeUnit.MINUTES.toMillis(510),
                ChargeRule.millisUntilScheduleEnd(evening, BEDTIME, MORNING));
        assertEquals(TimeUnit.MINUTES.toMillis(390),
                ChargeRule.millisUntilScheduleEnd(evening.plusHours(2), BEDTIME, MORNING));
        assertEquals(0, ChargeRule.millisUntilScheduleEnd(evening.plusHours(9), BEDTIME, MORNING));
    }

    @Test
    public void restOfNightUsesLocalEndTimeAcrossDaylightSaving() {
        ZonedDateTime evening = ZonedDateTime.parse("2026-10-03T22:00:00+10:00[Australia/Sydney]");
        assertEquals(TimeUnit.HOURS.toMillis(8),
                ChargeRule.millisUntilScheduleEnd(evening, BEDTIME, MORNING));
    }

    @Test
    public void recognisedMedicalAppsAreAlwaysExcluded() {
        assertTrue(AppCatalog.isMedicalApp("com.dexcom.g7", "G7"));
        assertTrue(AppCatalog.isMedicalApp("com.insulet.myblue.pdm", "5"));
        assertTrue(AppCatalog.isMedicalApp("au.example.app", "Omnipod 5"));
        assertFalse(AppCatalog.isMedicalApp("com.google.android.youtube", "YouTube"));
    }
}
