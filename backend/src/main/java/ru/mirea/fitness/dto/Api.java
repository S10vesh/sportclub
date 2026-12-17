package ru.mirea.fitness.dto;

import jakarta.validation.constraints.*;
import ru.mirea.fitness.domain.*;
import java.time.*;
import java.util.*;

/** Only these explicit DTOs cross the HTTP boundary; entities never do. */
public final class Api {
    private Api() {}
    public record Login(@NotBlank @Email @Size(max=120) String email, @NotBlank @Size(max=72) String password) {
        @Override public String toString() { return "Login[credentials redacted]"; }
    }
    public record Refresh(@Size(max=200) String refreshToken) {
        @Override public String toString() { return "Refresh[token redacted]"; }
    }
    public record PasswordChange(@NotBlank @Size(max=72) String currentPassword, @NotBlank @Size(max=72) String newPassword) {
        @Override public String toString() { return "PasswordChange[credentials redacted]"; }
    }
    public record UserView(UUID id, String email, String name, Set<Role> roles, boolean active, boolean mustChangePassword, long version, UUID memberId) {}
    public record Tokens(String accessToken, String refreshToken, long expiresIn, UserView user) {
        @Override public String toString() { return "Tokens[credentials redacted]"; }
    }
    public record UserCreate(@NotBlank @Email @Size(max=120) String email, @NotBlank @Size(max=120) String name,
            @NotEmpty @Size(max=3) Set<@NotNull Role> roles, @NotBlank @Size(max=72) String temporaryPassword, UUID memberId) {
        @Override public String toString() { return "UserCreate[credentials redacted]"; }
    }
    public record PasswordReset(@NotBlank @Size(max=72) String temporaryPassword) {
        @Override public String toString() { return "PasswordReset[credentials redacted]"; }
    }
    public record UserUpdate(@NotBlank @Email @Size(max=120) String email, @NotBlank @Size(max=120) String name,
            @NotEmpty @Size(max=3) Set<@NotNull Role> roles, @NotNull Boolean active, @NotNull @PositiveOrZero Long version, UUID memberId) {}
    public record MemberWrite(@NotBlank @Size(max=120) String fullName, @NotBlank @Pattern(regexp="[+0-9() \\-]{7,30}") String phone,
            @NotBlank @Email @Size(max=120) String email, @NotNull @Pattern(regexp="BASIC|PREMIUM|ANNUAL") String membershipType,
            @NotNull Boolean active, @PositiveOrZero Long version) {}
    public record MemberView(UUID id, String fullName, String phone, String email, String membershipType, boolean active, long version) {}
    public record BookingWrite(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,64}") String code, @NotNull UUID memberId,
            @NotBlank @Size(max=120) String trainingName, @NotBlank @Size(max=120) String trainerName,
            @NotNull LocalDate trainingDate, @NotNull LocalTime startTime,
            @NotNull @Min(30) @Max(240) Integer durationMinutes, @NotNull BookingStatus status,
            @NotBlank @Size(max=40) String category, @NotNull Boolean personal,
            @NotNull @Size(max=20) Set<@NotBlank @Size(max=40) @Pattern(regexp="[^|\\r\\n]+") String> tags, @PositiveOrZero Long version) {}
    public record BookingView(UUID id, String code, UUID memberId, String memberName, String trainingName,
            String trainerName, LocalDate trainingDate, LocalTime startTime, int durationMinutes, BookingStatus status,
            String category, boolean personal, LoadLevel loadLevel, Set<String> tags, boolean archived,
            LocalDateTime createdAt, LocalDateTime updatedAt, long version) {}
    public record Version(@NotNull @PositiveOrZero Long version) {}
    public record NoteWrite(@NotBlank @Size(max=2000) String text, @NotNull Boolean pinned, @PositiveOrZero Long version) {}
    public record NoteView(UUID id, UUID authorId, String authorName, String text, boolean pinned, Instant createdAt, Instant updatedAt, long version) {}
    public enum BulkAction { ARCHIVE, RESTORE, STATUS, ADD_TAG, REMOVE_TAG }
    public record Bulk(@NotEmpty @Size(max=200) Set<@NotNull UUID> ids, @NotNull BulkAction action,
            BookingStatus status, @Size(max=40) String tag) {}
    public record OperationError(String id, String message) {}
    public record BulkResult(List<UUID> succeeded, List<OperationError> errors) {}
    public enum ImportMode { NEW_ONLY, UPSERT }
    public record ImportApply(@NotNull UUID previewId) {}
    public record CsvError(long row, String message) {}
    public record CsvPreview(UUID previewId, ImportMode mode, int validRows, int errorRows, List<CsvError> errors, Instant expiresAt) {}
    public record CsvResult(int created, int updated, int skipped, List<CsvError> errors) {}
    public record Analytics(long total, long active, long archived, long personal, double averageDuration,
            Map<String,Long> byMember, Map<String,Long> byStatus, Map<String,Long> byLoadLevel) {}
    public record AuditView(UUID id, String actor, String eventType, String entityType, UUID entityId,
            Instant occurredAt, String description, String correlationId) {}
    public record PageView<T>(List<T> content, long totalElements, int totalPages, int number, int size) {
        public static <T> PageView<T> of(org.springframework.data.domain.Page<T> p) {
            return new PageView<>(p.getContent(),p.getTotalElements(),p.getTotalPages(),p.getNumber(),p.getSize());
        }
    }
    public static UserView user(UserAccount u) { return new UserView(u.id,u.email,u.name,Set.copyOf(u.roles),u.active,u.mustChangePassword,u.version,u.member==null?null:u.member.uuid); }
    public static MemberView member(Member m) { return new MemberView(m.uuid,m.fullName,m.phone,m.email,m.membershipType,m.active,m.version); }
    public static BookingView booking(Booking b) { return new BookingView(b.id,b.code,b.member.uuid,b.member.fullName,
            b.trainingName,b.trainerName,b.trainingDate,b.startTime,b.durationMinutes,b.status,b.category,b.personal,
            b.loadLevel(),Set.copyOf(b.tags),b.archived,b.createdAt,b.updatedAt,b.version); }
    public static NoteView note(BookingNote n) { return new NoteView(n.id,n.author.id,n.author.name,n.text,n.pinned,n.createdAt,n.updatedAt,n.version); }
    public static AuditView audit(AuditEvent e) { return new AuditView(e.id,e.actor,e.eventType,e.entityType,e.entityId,e.occurredAt,e.description,e.correlationId); }
}
