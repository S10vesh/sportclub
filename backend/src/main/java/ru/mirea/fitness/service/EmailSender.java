package ru.mirea.fitness.service;

@FunctionalInterface
public interface EmailSender {
    void sendCode(String recipient, String code);
}
