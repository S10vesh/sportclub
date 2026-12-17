package ru.mirea.fitness.controller;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.service.MemberService;
import java.util.*;
@RestController @RequestMapping("/api/members")
public class MemberController {
    private final MemberService members;
    public MemberController(MemberService members) { this.members=members; }
    @GetMapping public List<Api.MemberView> list() { return members.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('ADMIN')")
    public Api.MemberView create(@Valid @RequestBody Api.MemberWrite r) { return members.create(r); }
    @PutMapping("/{id}") @PreAuthorize("hasRole('ADMIN')")
    public Api.MemberView update(@PathVariable UUID id,@Valid @RequestBody Api.MemberWrite r) { return members.update(id,r); }
}
