package ru.mirea.fitness.controller;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.filter.BookingQuery;
import ru.mirea.fitness.service.*;
import java.io.IOException;
import java.util.UUID;
@RestController @RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService bookings;private final BulkService bulk;private final CsvService csv;private final NoteService notes;
    public BookingController(BookingService bookings,BulkService bulk,CsvService csv,NoteService notes) { this.bookings=bookings;this.bulk=bulk;this.csv=csv;this.notes=notes; }
    @GetMapping public Api.PageView<Api.BookingView> list(@Valid @ModelAttribute BookingQuery query,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="trainingDate,asc") String sort) {
        return bookings.list(query,page,size,sort);
    }
    @GetMapping("/{id}") public Api.BookingView get(@PathVariable UUID id) { return bookings.get(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.BookingView create(@Valid @RequestBody Api.BookingWrite r) { return bookings.create(r); }
    @PutMapping("/{id}") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.BookingView update(@PathVariable UUID id,@Valid @RequestBody Api.BookingWrite r) { return bookings.update(id,r); }
    @DeleteMapping("/{id}") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.BookingView archive(@PathVariable UUID id,@RequestParam long version) { return bookings.archive(id,version,true); }
    @PostMapping("/{id}/restore") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.BookingView restore(@PathVariable UUID id,@Valid @RequestBody Api.Version r) { return bookings.archive(id,r.version(),false); }
    @DeleteMapping("/{id}/permanent") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasRole('ADMIN')")
    public void permanent(@PathVariable UUID id,@RequestParam long version) { bookings.permanentDelete(id,version); }
    @PostMapping("/bulk") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.BulkResult bulk(@Valid @RequestBody Api.Bulk r) { return bulk.apply(r); }
    @PostMapping(value="/import/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.CsvPreview preview(@RequestPart MultipartFile file,@RequestParam Api.ImportMode mode) throws IOException { return csv.preview(file.getBytes(),mode); }
    @PostMapping("/import/apply") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.CsvResult apply(@Valid @RequestBody Api.ImportApply r) { return csv.apply(r.previewId()); }
    @GetMapping(value="/export",produces="text/csv")
    public ResponseEntity<byte[]> export(@Valid @ModelAttribute BookingQuery query,@RequestParam(defaultValue="trainingDate,asc") String sort) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=bookings.csv")
            .header(HttpHeaders.CACHE_CONTROL,"no-store").contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(csv.export(query,sort));
    }
    @GetMapping("/{id}/notes") public java.util.List<Api.NoteView> notes(@PathVariable UUID id) { return notes.list(id); }
    @PostMapping("/{id}/notes") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.NoteView note(@PathVariable UUID id,@Valid @RequestBody Api.NoteWrite r) { return notes.create(id,r); }
    @PutMapping("/{id}/notes/{noteId}") @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public Api.NoteView updateNote(@PathVariable UUID id,@PathVariable UUID noteId,@Valid @RequestBody Api.NoteWrite r) { return notes.update(id,noteId,r); }
    @DeleteMapping("/{id}/notes/{noteId}") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAnyRole('EDITOR','ADMIN')")
    public void deleteNote(@PathVariable UUID id,@PathVariable UUID noteId,@RequestParam long version) { notes.delete(id,noteId,version); }
}
