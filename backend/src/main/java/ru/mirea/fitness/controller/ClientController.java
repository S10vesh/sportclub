package ru.mirea.fitness.controller;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.*;
import ru.mirea.fitness.service.*;
import java.util.*;
@RestController @RequestMapping("/api/client")
public class ClientController {
    private final ClientOrderService clients;private final QrService qr;
    public ClientController(ClientOrderService clients,QrService qr) { this.clients=clients;this.qr=qr; }
    @GetMapping("/me") public Api.MemberView profile() { return clients.profile(); }
    @GetMapping("/catalog") public ClientApi.Catalog catalog() { return clients.catalog(); }
    @GetMapping("/memberships") public List<ClientApi.MembershipView> memberships() { return clients.memberships(); }
    @GetMapping("/orders") public Api.PageView<ClientApi.OrderView> orders(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) { return clients.orders(page,size); }
    @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED)
    public ClientApi.OrderView buy(@Valid @RequestBody ClientApi.Purchase r) {
        UUID id=clients.prepare(r);return clients.checkout(id);
    }
    @GetMapping("/orders/{id}") public ClientApi.OrderView order(@PathVariable UUID id) { return clients.get(id); }
    @PostMapping("/orders/{id}/checkout") public ClientApi.OrderView checkout(@PathVariable UUID id) { return clients.checkout(id); }
    @PostMapping("/orders/{id}/refresh") public ClientApi.OrderView refresh(@PathVariable UUID id) { return clients.refresh(id); }
    @GetMapping(value="/orders/{id}/qr",produces=MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable UUID id) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL,"no-store").contentType(MediaType.IMAGE_PNG).body(qr.png(clients.qrUrl(id)));
    }
}
