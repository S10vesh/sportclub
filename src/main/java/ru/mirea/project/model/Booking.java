package ru.mirea.project.model;

import java.time.LocalDateTime;

public class Booking {
    private long id;
    private long clientId;
    private String trainingName;
    private String coachName;
    private LocalDateTime trainingDate;
    private BookingStatus status;
    private int durationMinutes;
    private String category;

    public Booking() {}

    public Booking(long id, long clientId, String trainingName, String coachName, LocalDateTime trainingDate, BookingStatus status, int durationMinutes, String category) {
        this.id = id;
        this.clientId = clientId;
        this.trainingName = trainingName;
        this.coachName = coachName;
        this.trainingDate = trainingDate;
        this.status = status;
        this.durationMinutes = durationMinutes;
        this.category = category;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getClientId() { return clientId; }
    public void setClientId(long clientId) { this.clientId = clientId; }
    public String getTrainingName() { return trainingName; }
    public void setTrainingName(String trainingName) { this.trainingName = trainingName; }

    public String getCoachName() { return coachName; }
    public void setCoachName(String coachName) { this.coachName = coachName; }

    public LocalDateTime getTrainingDate() { return trainingDate; }
    public void setTrainingDate(LocalDateTime trainingDate) { this.trainingDate = trainingDate; }

    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }

    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    @Override
    public String toString() {
        return String.format("Запись [ID=%d, ClientID=%d, Тренировка='%s', Тренер='%s', Дата=%s, Статус=%s, Длительность=%d мин., Категория=%s]",
                id, clientId, trainingName, coachName, trainingDate, status != null ? status.getDescription() : "Н/Д", durationMinutes, category);
    }
}
