package ru.mirea.fitness.controller;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.service.AdminService;
import java.util.UUID;
@RestController @RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final ru.mirea.fitness.service.ClientOrderService orders;
    public AdminController(AdminService admin,ru.mirea.fitness.service.ClientOrderService orders) { this.admin=admin;this.orders=orders; }
    @GetMapping("/orders") public Api.PageView<ru.mirea.fitness.dto.ClientApi.OrderView> orders(@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size) { return orders.adminOrders(page,size); }
    @GetMapping("/users") public Api.PageView<Api.UserView> users(@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="email,asc") String sort) { return admin.users(page,size,sort); }
    @PostMapping("/users") @ResponseStatus(HttpStatus.CREATED)
    public Api.UserView create(@Valid @RequestBody Api.UserCreate r) { return admin.create(r); }
    @PutMapping("/users/{id}") public Api.UserView update(@PathVariable UUID id,@Valid @RequestBody Api.UserUpdate r) { return admin.update(id,r); }
    @PostMapping("/users/{id}/reset-password") public Api.UserView reset(@PathVariable UUID id,@Valid @RequestBody Api.PasswordReset r) { return admin.reset(id,r); }
    @GetMapping("/audit") public Api.PageView<Api.AuditView> audit(@RequestParam(required=false) String q,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="occurredAt,desc") String sort) { return admin.audit(q,page,size,sort); }
}
