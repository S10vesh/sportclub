package ru.mirea.project.service;

@FunctionalInterface
public interface EmailSender {
    void sendCode(String recipient, String code);
}
