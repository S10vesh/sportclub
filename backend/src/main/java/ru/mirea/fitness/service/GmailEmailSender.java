package ru.mirea.fitness.service;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import ru.mirea.fitness.error.ApiException;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.*;
import java.util.Properties;

@org.springframework.stereotype.Component
public class GmailEmailSender implements EmailSender {
    @Override public void sendCode(String recipient, String code) {
        Properties settings = new Properties();
        Path file = Path.of(System.getenv().getOrDefault("MAIL_CONFIG_PATH", "mail.properties"));
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) { settings.load(reader); }
            catch (IOException e) { throw ApiException.bad("Не удалось прочитать mail.properties."); }
        }
        String username = setting(settings, "MAIL_USERNAME");
        String password = setting(settings, "MAIL_APP_PASSWORD").replace(" ", "");
        if (username.isBlank() || password.isBlank())
            throw ApiException.bad("Отправка почты не настроена. Заполните MAIL_USERNAME и MAIL_APP_PASSWORD в mail.properties по инструкции НАСТРОЙКА_ПОЧТЫ.txt.");
        String provider = setting(settings, "MAIL_PROVIDER");
        if (!provider.isBlank() && !provider.equalsIgnoreCase("gmail") && !provider.equalsIgnoreCase("mailru"))
            throw ApiException.bad("MAIL_PROVIDER должен быть mailru или gmail.");
        boolean mailru = provider.equalsIgnoreCase("mailru");
        Properties smtp = new Properties();
        smtp.setProperty("mail.smtp.host", mailru ? "smtp.mail.ru" : "smtp.gmail.com");
        smtp.setProperty("mail.smtp.port", mailru ? "465" : "587");
        smtp.setProperty("mail.smtp.auth", "true");
        smtp.setProperty("mail.smtp.ssl.enable", Boolean.toString(mailru));
        smtp.setProperty("mail.smtp.starttls.enable", Boolean.toString(!mailru));
        smtp.setProperty("mail.smtp.starttls.required", Boolean.toString(!mailru));
        smtp.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        smtp.setProperty("mail.smtp.connectiontimeout", "10000");
        smtp.setProperty("mail.smtp.timeout", "15000");
        smtp.setProperty("mail.smtp.writetimeout", "15000");
        Session session = Session.getInstance(smtp);
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(username));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipient, true));
            message.setSubject("Спортклуб — подтверждение почты", "UTF-8");
            message.setText("Ваш код подтверждения: " + code
                    + "\n\nКод действует 10 минут. Никому не сообщайте его."
                    + "\nЕсли вы не запрашивали код, проигнорируйте это письмо.", "UTF-8");
            Transport.send(message, username, password);
        } catch (AuthenticationFailedException e) {
            throw ApiException.bad("Почтовый сервер отклонил авторизацию. Проверьте MAIL_PROVIDER, адрес отправителя и пароль для внешнего приложения в mail.properties.");
        } catch (MessagingException e) {
            // Не выводим SMTP-диалог, пароль или содержимое письма в журнал.
            throw ApiException.bad("Не удалось отправить письмо. Проверьте интернет, разрешение доступа по SMTP и настройки почты, затем попробуйте снова.");
        }
    }
    private String setting(Properties settings, String key) {
        String env = System.getenv(key);
        return (env == null ? settings.getProperty(key, "") : env).strip();
    }
}
