package ru.mirea.project.model;

public class Client {
    private int id;
    private String fullName;
    private String phone;
    private String email;

    public Client() {}

    public Client(int id, String fullName, String phone, String email) {
        this.id = id;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    @Override
    public String toString() {
        return "Клиент [id=" + id + ", имя=" + fullName + ", телефон=" + phone + "]";
    }
}