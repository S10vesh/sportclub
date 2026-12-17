package ru.mirea.fitness.android;
import org.junit.Test;
import static org.junit.Assert.*;
import ru.mirea.fitness.android.util.ClubRules;
import java.util.*;
public class ClubRulesTest {
    @Test public void passwordUsesSameRulesAsServer(){
        assertNotNull(ClubRules.passwordError("short"));assertNotNull(ClubRules.passwordError("a".repeat(16)));
        assertNotNull(ClubRules.passwordError("A".repeat(16)+"1!"));assertNull(ClubRules.passwordError("Aa1!"+"x".repeat(12)));
        assertNotNull(ClubRules.passwordError("Aa1!"+"я".repeat(35)));assertNull(ClubRules.passwordError("Aa1!"+"я".repeat(34)));
    }
    @Test public void durationLimitsAreInclusive(){assertEquals(30,ClubRules.duration("30"));assertEquals(240,ClubRules.duration(" 240 "));assertThrows(IllegalArgumentException.class,()->ClubRules.duration("29"));assertThrows(IllegalArgumentException.class,()->ClubRules.duration("241"));}
    @Test public void tagsTrimDeduplicateAndRejectCsvSeparators(){assertEquals(new LinkedHashSet<>(Arrays.asList("утро","йога")),ClubRules.tags(" утро, йога, утро, "));assertThrows(IllegalArgumentException.class,()->ClubRules.tags("bad|tag"));assertThrows(IllegalArgumentException.class,()->ClubRules.tags("x".repeat(41)));}
    @Test public void statusesMatchFitnessDomain(){assertArrayEquals(new String[]{"PLANNED","CONFIRMED","COMPLETED","CANCELLED"},ClubRules.STATUSES);assertEquals("Отменена",ClubRules.label("CANCELLED"));assertEquals("Обычная",ClubRules.label("NORMAL"));assertEquals("Интенсивная",ClubRules.label("INTENSE"));assertEquals("Оплачено",ClubRules.label("SUCCEEDED"));}
}
