package ru.mirea.project.repository;

import ru.mirea.project.model.Client;
import java.util.List;
import java.util.Optional;

public interface ClientRepository {
    Client save(Client client);
    Client update(Client client);
    Optional<Client> findById(long id);
    List<Client> findAll();
    boolean deleteById(long id);
}
