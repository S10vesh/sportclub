package ru.mirea.project.service;

import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.model.Client;
import ru.mirea.project.repository.ClientRepository;
import java.util.Locale;
import java.util.Set;

public class ClientService {
    private final ClientRepository clients;
    public ClientService(ClientRepository clients) { this.clients = clients; }

    public Client createClient(Client value) {
        return clients.save(validate(value, 0));
    }
    public Client updateClient(Client value) {
        if (value.getId() <= 0) throw new BusinessException("Выберите клиента для редактирования.");
        return clients.update(validate(value, value.getId()));
    }
    private Client validate(Client value, long id) {
        String name = required(value.getFullName(), "ФИО", 120);
        if (!name.matches("\\p{L}+(?:-\\p{L}+)*(?: +\\p{L}+(?:-\\p{L}+)*)+"))
            throw new BusinessException("Введите минимум два слова в ФИО, например Иван Иванов. Допустимы только буквы, пробелы и дефисы.");
        String phone = required(value.getPhone(), "Телефон", 30);
        String email = EmailVerificationService.normalizeEmail(value.getEmail());
        if (!phone.matches("\\+?[0-9 ()-]+") || phone.replaceAll("\\D", "").length() < 7
                || phone.replaceAll("\\D", "").length() > 15)
            throw new BusinessException("Телефон должен содержать от 7 до 15 цифр. Допустимы +, пробелы, скобки и дефисы.");
        if (value.getMembershipType() == null || !Set.of("BASIC", "PREMIUM", "ANNUAL").contains(value.getMembershipType()))
            throw new BusinessException("Выберите абонемент: BASIC, PREMIUM или ANNUAL.");
        for (Client existing : clients.findAll()) {
            if (existing.getId() == id) continue;
            if (existing.getPhone().replaceAll("\\D", "").equals(phone.replaceAll("\\D", "")))
                throw new BusinessException("Клиент с таким телефоном уже существует.");
            if (existing.getEmail().equalsIgnoreCase(email))
                throw new BusinessException("Клиент с таким email уже существует.");
        }
        return new Client(id, name, phone, email, value.getMembershipType(), value.isActive());
    }
    public void deleteClient(long id) {
        if (!clients.deleteById(id))
            throw new ru.mirea.project.exception.EntityNotFoundException("Клиент уже удалён. Обновите список.");
    }
    private String required(String value, String field, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max)
            throw new BusinessException(field + ": введите от 1 до " + max + " символов.");
        return value.strip();
    }
}
