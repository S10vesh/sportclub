package ru.mirea.project.model;
public class Client {
    private long id;
    private final String fullName;
    private final String phone;
    private final String email;
    private final String membershipType;
    private final boolean active;
    public Client(long id, String fullName, String phone, String email) {
        this(id, fullName, phone, email, "BASIC", true);
    }
    public Client(long id, String fullName, String phone, String email, String membershipType, boolean active) {
        this.id = id; this.fullName = fullName; this.phone = phone; this.email = email;
        this.membershipType = membershipType; this.active = active;
    }
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getMembershipType() { return membershipType; }
    public boolean isActive() { return active; }
    @Override public String toString() { return fullName + " — " + phone; }
}
