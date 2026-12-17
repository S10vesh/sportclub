package ru.mirea.fitness;
import org.junit.jupiter.api.Test;
import ru.mirea.fitness.domain.LoadLevel;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.filter.BookingFilter;
import ru.mirea.fitness.security.Passwords;
import ru.mirea.fitness.service.CsvService;
import static org.junit.jupiter.api.Assertions.*;
class RulesTest {
    @Test void loadBoundaries() {
        assertEquals(LoadLevel.NORMAL,LoadLevel.of(30));assertEquals(LoadLevel.NORMAL,LoadLevel.of(60));
        assertEquals(LoadLevel.INTENSE,LoadLevel.of(61));assertEquals(LoadLevel.INTENSE,LoadLevel.of(90));
        assertEquals(LoadLevel.HIGH,LoadLevel.of(91));assertEquals(LoadLevel.HIGH,LoadLevel.of(240));
    }
    @Test void passwordPolicyAndBcryptByteLimit() {
        assertDoesNotThrow(()->Passwords.validate("CorrectPassword1!"));
        for(String weak:new String[]{"short","onlylowercase12!","NOLOWERCASE12!","NoNumbersHere!","NoSpecial12345","Aa1!"+"я".repeat(35)})
            assertThrows(ApiException.class,()->Passwords.validate(weak),weak);
        assertThrows(ApiException.class,()->Passwords.validate(null));
    }
    @Test void searchMetacharactersAreLiteralAndCsvCannotExecuteFormula() {
        assertEquals("%a\\%b\\_c\\\\d%",BookingFilter.like("A%B_C\\D"));
        assertEquals("'=HYPERLINK(1)",CsvService.safe("=HYPERLINK(1)"));
        assertEquals("'-cmd",CsvService.safe("-cmd"));assertEquals("Йога",CsvService.safe("Йога"));
    }
}
