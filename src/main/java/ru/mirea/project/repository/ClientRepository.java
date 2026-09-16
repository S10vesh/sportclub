package ru.mirea.project.repository;

import ru.mirea.project.model.Client;
import java.util.List;
import java.util.Optional;

public interface ClientRepository {
    Client save(Client client);
    Optional<Client> findById(int id);
    List<Client> findAll();
    Client update(Client client);
    boolean deleteById(int id);
}