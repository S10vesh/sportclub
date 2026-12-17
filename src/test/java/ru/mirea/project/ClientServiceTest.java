package ru.mirea.project;

import org.junit.jupiter.api.Test;
import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.model.Client;
import ru.mirea.project.repository.ClientRepository;
import ru.mirea.project.service.ClientService;
import java.lang.reflect.Proxy;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ClientServiceTest {
    private ClientService service(List<Client> existing) {
        ClientRepository repository = (ClientRepository) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class[]{ClientRepository.class}, (p, m, a) -> switch (m.getName()) {
                    case "findAll" -> existing;
                    case "deleteById" -> existing.stream().anyMatch(c -> c.getId() == (long) a[0]);
                    case "save" -> { Client c = (Client) a[0]; c.setId(42); yield c; }
                    case "update" -> a[0];
                    default -> throw new UnsupportedOperationException(m.getName());
                });
        return new ClientService(repository);
    }
    @Test void createsAndNormalizesClient() {
        Client c = service(List.of()).createClient(new Client(0," Анна Иванова ","+7 900 123-45-67"," ANNA@EXAMPLE.ORG ","PREMIUM",false));
        assertEquals(42,c.getId()); assertEquals("Анна Иванова",c.getFullName());
        assertEquals("anna@example.org",c.getEmail()); assertFalse(c.isActive());
    }
    @Test void rejectsInvalidFields() {
        for (Client c : List.of(
                new Client(0," ","+79001234567","a@example.org"),
                new Client(0,"Вадим123","+79001234567","a@example.org"),
                new Client(0,"Вадим!","+79001234567","a@example.org"),
                new Client(0,"-Вадим","+79001234567","a@example.org"),
                new Client(0,"x".repeat(121),"+79001234567","a@example.org"),
                new Client(0,"Анна Иванова","abc","a@example.org"),
                new Client(0,"Анна Иванова","123","a@example.org"),
                new Client(0,"Анна Иванова","7900+1234567","a@example.org"),
                new Client(0,"Анна Иванова","1234567890123456","a@example.org"),
                new Client(0,"Анна Иванова","+79001234567","wrong-email"),
                new Client(0,"Анна Иванова","+79001234567","a@example.org","WRONG",true))) {
            assertThrows(BusinessException.class, () -> service(List.of()).createClient(c));
        }
    }
    @Test void acceptsFullNameAndHyphen() {
        assertDoesNotThrow(() -> service(List.of()).createClient(
                new Client(0,"Вадим Вадимович Вадимов-Петров","+7 (900) 123-45-67","v@example.org")));
    }
    @Test void deletesExistingClientAndReportsMissingClient() {
        ClientService service = service(List.of(new Client(7,"Вадим","1234567","v@example.org")));
        assertDoesNotThrow(() -> service.deleteClient(7));
        assertThrows(ru.mirea.project.exception.EntityNotFoundException.class, () -> service.deleteClient(8));
    }
    @Test void rejectsDuplicateContactsDespiteFormatting() {
        Client old = new Client(1,"Анна Иванова","+7 (900) 123-45-67","ANNA@example.org");
        ClientService service = service(List.of(old));
        assertThrows(BusinessException.class, () -> service.createClient(new Client(0,"Иван Иванов","+79001234567","other@example.org")));
        assertThrows(BusinessException.class, () -> service.createClient(new Client(0,"Иван Иванов","+79009999999","anna@example.org")));
    }
    @Test void requiresTwoWordsAndValidDomain() {
        for (String name : List.of("Вадим", "Анна-Мария"))
            assertThrows(BusinessException.class, () -> service(List.of()).createClient(
                    new Client(0, name, "79001234567", "a@mail.ru")));
        for (String email : List.of("a@mail.ru8", "a@mail8.ru", "a@mail..ru", "a@-mail.ru", "a@mail.r"))
            assertThrows(BusinessException.class, () -> service(List.of()).createClient(
                    new Client(0, "Вадим Иванов", "79001234567", email)));
        assertDoesNotThrow(() -> service(List.of()).createClient(
                new Client(0, "Вадим Иванов", "79001234567", "vadim8@mail.ru")));
    }
    @Test void editsClientWithoutConflictingWithOwnContacts() {
        Client old = new Client(7, "Вадим Иванов", "79001234567", "a@mail.ru");
        Client changed = service(List.of(old)).updateClient(
                new Client(7, "Вадим Петров", old.getPhone(), old.getEmail(), "ANNUAL", false));
        assertEquals(7, changed.getId()); assertEquals("Вадим Петров", changed.getFullName());
        assertEquals("ANNUAL", changed.getMembershipType()); assertFalse(changed.isActive());
        Client other = new Client(8, "Анна Иванова", "79007654321", "b@mail.ru");
        assertThrows(BusinessException.class, () -> service(List.of(old, other)).updateClient(
                new Client(7, "Вадим Петров", other.getPhone(), old.getEmail())));
        assertThrows(BusinessException.class, () -> service(List.of(old)).updateClient(
                new Client(7, "Вадим", old.getPhone(), old.getEmail())));
    }
}
