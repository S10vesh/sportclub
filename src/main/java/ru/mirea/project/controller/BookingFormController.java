package ru.mirea.project.controller;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
import ru.mirea.project.model.*;
import ru.mirea.project.exception.BusinessException;
import java.time.*;
import java.time.format.*;
import java.util.List;

public class BookingFormController {
    @FXML private ComboBox<Client> client;
    @FXML private TextField coach, time, duration, trainingName, category;
    @FXML private DatePicker date;
    @FXML private ComboBox<BookingStatus> status;
    private long id;
    public void populate(List<Client> clients, Booking booking) {
        client.getItems().setAll(clients);
        client.setConverter(new StringConverter<>() {
            public String toString(Client c) { return c == null ? "" : c.getFullName() + " · " + c.getPhone(); }
            public Client fromString(String s) { throw new UnsupportedOperationException(); }
        });
        status.getItems().setAll(BookingStatus.values());
        status.setConverter(new StringConverter<>() {
            public String toString(BookingStatus s) { return s == null ? "" : s.getDescription(); }
            public BookingStatus fromString(String s) { throw new UnsupportedOperationException(); }
        });
        status.setValue(BookingStatus.PLANNED);
        date.setValue(LocalDate.now().plusDays(1)); time.setText("10:00"); duration.setText("60");
        if (booking == null) { status.setDisable(true); return; }
        id = booking.getId();
        clients.stream().filter(c -> c.getId() == booking.getClientId()).findFirst().ifPresent(client::setValue);
        coach.setText(booking.getCoachName()); date.setValue(booking.getTrainingDate().toLocalDate());
        time.setText(booking.getTrainingDate().toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm")));
        duration.setText(String.valueOf(booking.getDurationMinutes())); status.setValue(booking.getStatus());
        trainingName.setText(booking.getTrainingName()); category.setText(booking.getCategory());
    }
    public Booking read() {
        if (client.getValue() == null) throw new BusinessException("Выберите клиента из списка.");
        if (date.getValue() == null) throw new BusinessException("Выберите дату тренировки.");
        LocalTime parsedTime;
        try { parsedTime = LocalTime.parse(time.getText().trim(), DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)); }
        catch (DateTimeParseException e) { throw new BusinessException("Время должно иметь формат ЧЧ:ММ, например 18:30."); }
        int minutes;
        try { minutes = Integer.parseInt(duration.getText().trim()); }
        catch (NumberFormatException e) { throw new BusinessException("Длительность должна быть целым числом минут от 30 до 240."); }
        return new Booking(id, client.getValue().getId(), trainingName.getText(), coach.getText(), date.getValue().atTime(parsedTime), status.getValue(), minutes, category.getText());
    }
}
