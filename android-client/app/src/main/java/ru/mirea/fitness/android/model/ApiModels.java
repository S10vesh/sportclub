package ru.mirea.fitness.android.model;

import java.util.*;

/** DTO match the KR3 REST contract. Dates remain ISO strings; no database code runs on Android. */
public final class ApiModels {
    private ApiModels() {}
    public enum Role { VIEWER, EDITOR, ADMIN, CLIENT }
    public static final class LoginRequest {
        public String email, password; public final String clientType="NATIVE";
        public LoginRequest(String email,String password){this.email=email;this.password=password;}
    }
    public static final class RefreshRequest {
        public String refreshToken; public RefreshRequest(String value){refreshToken=value;}
    }
    public static final class CurrentUser {
        public String id,email,name,memberId; public Set<Role> roles; public boolean active,mustChangePassword;public long version;
        public boolean isAdmin(){return roles!=null&&roles.contains(Role.ADMIN);}
        public boolean canEdit(){return isAdmin()||(roles!=null&&roles.contains(Role.EDITOR));}
        public boolean isClient(){return roles!=null&&roles.contains(Role.CLIENT);}
    }
    public static final class AuthResponse { public String accessToken,refreshToken;public long expiresIn;public CurrentUser user; }
    public static final class Page<T> { public List<T> content=new ArrayList<>();public long totalElements;public int totalPages,number,size; }
    public static final class Booking {
        public String id,code,memberId,memberName,trainingName,trainerName,trainingDate,startTime,status,category,loadLevel,createdAt,updatedAt;
        public int durationMinutes;public boolean personal,archived;public Set<String> tags;public long version;
    }
    public static final class Member {
        public String id,fullName,phone,email,membershipType;public boolean active;public long version;
        @Override public String toString(){return fullName+(active?"":" (отключён)");}
    }
    public static final class Note {public String id,authorId,authorName,text,createdAt,updatedAt;public boolean pinned;public long version;}
    public static final class Analytics {
        public long total,active,archived,personal;public double averageDuration;
        public Map<String,Long> byMember,byStatus,byLoadLevel;
    }
    public static final class BulkError {public String id,message;}
    public static final class BulkResult {public List<String> succeeded;public List<BulkError> errors;}
    public static final class CsvError {public int row;public String message;}
    public static final class CsvPreview {public String previewId,mode,expiresAt;public int validRows,errorRows;public List<CsvError> errors;}
    public static final class CsvResult {public int created,updated,skipped;public List<CsvError> errors;}
    public static final class Audit {public String id,actor,eventType,entityType,entityId,occurredAt,description,correlationId;}
    public static final class Plan {public String id,code,name,description,currency;public double price;public int durationDays;public Integer visitLimit;}
    public static final class Catalog {public List<Plan> plans;public boolean paymentsConfigured;}
    public static final class Order {public String id,planName,memberName,currency,status,checkoutUrl,createdAt,paidAt,providerPaymentId;public double amount;public boolean test;}
    public static final class Membership {public String id,orderId,planName,startsAt,expiresAt,status;public Integer visitLimit;}
    public static final class CodeSent {public String ticket;public int expiresInSeconds,resendAfterSeconds;}
}
