package ru.mirea.project.model;

import java.time.LocalDateTime;

public class Booking {
    private int id;
    private int clientId;
    private String coachName;
    private LocalDateTime trainingDate;
    private String status;
    private double price;

    public Booking() {}

    public Booking(int id, int clientId, String coachName, LocalDateTime trainingDate, String status, double price) {
        this.id = id;
        this.clientId = clientId;
        this.coachName = coachName;
        this.trainingDate = trainingDate;
        this.status = status;
        this.price = price;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getClientId() { return clientId; }
    public void setClientId(int clientId) { this.clientId = clientId; }
    public String getCoachName() { return coachName; }
    public void setCoachName(String coachName) { this.coachName = coachName; }
    public LocalDateTime getTrainingDate() { return trainingDate; }
    public void setTrainingDate(LocalDateTime trainingDate) { this.trainingDate = trainingDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }

    @Override
    public String toString() {
        return "Запись [id=" + id + ", тренер=" + coachName + ", дата=" + trainingDate + ", статус=" + status + "]";
    }
}