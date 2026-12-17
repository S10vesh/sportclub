package ru.mirea.project.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import ru.mirea.project.model.Client;
import ru.mirea.project.service.EmailVerificationService;
import javafx.animation.*;
import javafx.concurrent.Task;
import javafx.util.Duration;
import java.util.UUID;

public class ClientFormController {
    private long clientId;
    @FXML private TextField fullName, phone, email;
    @FXML private ComboBox<String> membership;
    @FXML private CheckBox active;
    @FXML private TextField verificationCode;
    @FXML private Button sendCode;
    @FXML private Label verificationStatus;
    private EmailVerificationService verification;
    private UUID ticket;
    private String originalEmail;
    private boolean sending, closed;
    private Timeline timer;
    @FXML public void initialize() {
        fullName.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("[\\p{L} -]{0,120}") ? change : null));
        phone.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("\\+?[0-9 ()-]{0,29}") ? change : null));
        membership.getItems().setAll("BASIC", "PREMIUM", "ANNUAL");
        membership.setValue("BASIC");
        active.setSelected(true);
        verificationCode.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("[0-9]{0,6}") ? change : null));
        email.textProperty().addListener((o, old, value) -> {
            verificationCode.clear();
            if (verification != null) verification.discard(ticket);
            ticket = null;
            verificationStatus.setText("Отправьте код на указанный email и введите его перед сохранением.");
            updateVerificationControls();
        });
    }
    public void configureVerification(EmailVerificationService service) {
        verification = service;
        timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateVerificationControls()));
        timer.setCycleCount(Timeline.INDEFINITE); timer.play();
        updateVerificationControls();
    }
    public boolean needsVerification() {
        return originalEmail == null || !originalEmail.equalsIgnoreCase(email.getText().strip());
    }
    public UUID verificationTicket() { return ticket; }
    public String enteredCode() { return verificationCode.getText(); }
    public boolean isSending() { return sending; }
    @FXML private void sendCode() {
        if (sending || verification == null) return;
        final String address;
        try { address = EmailVerificationService.normalizeEmail(email.getText()); }
        catch (ru.mirea.project.exception.BusinessException e) { verificationStatus.setText(e.getMessage()); return; }
        sending = true; email.setDisable(true); verificationCode.clear();
        verificationStatus.setText("Отправляем письмо…"); updateVerificationControls();
        Task<UUID> task = new Task<>() {
            @Override protected UUID call() { return verification.send(address); }
        };
        task.setOnSucceeded(e -> {
            sending = false;
            if (closed) { verification.discard(task.getValue()); return; }
            ticket = task.getValue(); email.setDisable(false);
            verificationStatus.setText("Код отправлен. Проверьте почту и папку «Спам». Он действует 10 минут.");
            updateVerificationControls();
        });
        task.setOnFailed(e -> {
            sending = false;
            if (closed) return;
            email.setDisable(false);
            verificationStatus.setText(task.getException() instanceof ru.mirea.project.exception.BusinessException
                    ? task.getException().getMessage() : "Не удалось отправить код. Попробуйте снова.");
            updateVerificationControls();
        });
        Thread thread = new Thread(task, "email-verification"); thread.setDaemon(true); thread.start();
    }
    private void updateVerificationControls() {
        boolean required = needsVerification();
        long seconds = verification == null ? 0 : verification.resendSeconds(email.getText());
        sendCode.setDisable(sending || !required || seconds > 0);
        sendCode.setText(sending ? "Отправка…" : seconds > 0 ? "Повторить через " + seconds + " с"
                : ticket == null ? "Отправить код" : "Отправить повторно");
        verificationCode.setDisable(sending || !required);
        if (!required) verificationStatus.setText("Email не изменён — повторное подтверждение не требуется.");
    }
    public void close() {
        closed = true;
        if (timer != null) timer.stop();
        if (verification != null) verification.discard(ticket);
    }
    public Client read() {
        return new Client(clientId, fullName.getText(), phone.getText(), email.getText(),
                membership.getValue(), active.isSelected());
    }
    public void populate(Client client) {
        if (client == null) return;
        originalEmail = client.getEmail().strip();
        clientId = client.getId();
        fullName.setText(client.getFullName()); phone.setText(client.getPhone());
        email.setText(client.getEmail()); membership.setValue(client.getMembershipType());
        active.setSelected(client.isActive());
    }
}
