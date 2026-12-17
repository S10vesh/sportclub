package ru.mirea.fitness.service;

import jakarta.validation.Validator;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.filter.BookingQuery;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.CurrentUser;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.time.*;
import java.util.*;

@Service
public class CsvService {
    public static final String[] HEADERS={"code","memberId","trainingName","trainerName","trainingDate","startTime","durationMinutes","status","category","personal","tags"};
    private record Row(long line,Api.BookingWrite value) {}
    private record Parsed(List<Row> valid,List<Api.CsvError> errors) {}
    private final BookingRepository bookings;private final MemberRepository members;private final ImportRepository previews;
    private final UserRepository users;private final BookingService service;private final AuditService audit;private final Validator validator;
    public CsvService(BookingRepository bookings,MemberRepository members,ImportRepository previews,UserRepository users,
            BookingService service,AuditService audit,Validator validator) {
        this.bookings=bookings;this.members=members;this.previews=previews;this.users=users;this.service=service;this.audit=audit;this.validator=validator;
    }
    @Transactional public Api.CsvPreview preview(byte[] bytes,Api.ImportMode mode) {
        if(bytes.length==0 || bytes.length>2*1024*1024) throw ApiException.bad("Размер CSV: от 1 байта до 2 МБ");
        String csv;
        try { csv=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString(); }
        catch(CharacterCodingException e) { throw ApiException.bad("Нужна кодировка UTF-8"); }
        if(csv.startsWith("\uFEFF")) csv=csv.substring(1);
        Parsed parsed=parse(csv,mode);
        ImportPreview p=new ImportPreview();p.owner=users.findById(CurrentUser.get().id).orElseThrow(ApiException::unauthorized);p.mode=mode.name();p.csvText=csv;
        p.expiresAt=Instant.now().plusSeconds(1800);previews.saveAndFlush(p);
        return new Api.CsvPreview(p.id,mode,parsed.valid.size(),parsed.errors.size(),parsed.errors,p.expiresAt);
    }
    @Transactional public Api.CsvResult apply(UUID id) {
        ImportPreview p=previews.lockById(id).orElseThrow(()->ApiException.missing("Предварительная проверка не найдена"));
        if(!p.owner.id.equals(CurrentUser.get().id)) throw ApiException.forbidden("Файл проверен другим пользователем");
        if(p.applied) throw ApiException.conflict("Этот импорт уже применен");
        if(p.expiresAt.isBefore(Instant.now())) throw ApiException.conflict("Срок проверки истек. Загрузите файл заново");
        Parsed parsed=parse(p.csvText,Api.ImportMode.valueOf(p.mode));
        if(!parsed.errors.isEmpty()) throw ApiException.conflict("Импорт не применен: исправьте ошибки и повторите проверку");
        int created=0,updated=0;
        for(Row row:parsed.valid) {
            var old=bookings.findByCode(row.value.code());
            if(old.isEmpty()) { service.create(row.value);created++; }
            else {
                Booking b=old.get();var r=row.value;
                service.update(b.id,new Api.BookingWrite(r.code(),r.memberId(),r.trainingName(),r.trainerName(),r.trainingDate(),
                    r.startTime(),r.durationMinutes(),r.status(),r.category(),r.personal(),r.tags(),b.version));updated++;
            }
        }
        p.applied=true;audit.record("CSV_IMPORT","IMPORT",id,"Создано: "+created+", обновлено: "+updated);
        return new Api.CsvResult(created,updated,0,List.of());
    }
    private Parsed parse(String csv,Api.ImportMode mode) {
        List<Row> valid=new ArrayList<>();List<Api.CsvError> errors=new ArrayList<>();Set<String> codes=new HashSet<>();
        CSVFormat format=CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(false).setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW).get();
        try(CSVParser parser=CSVParser.parse(csv,format)) {
            if(!parser.getHeaderNames().equals(List.of(HEADERS))) throw ApiException.bad("CSV должен содержать заголовки в порядке: "+String.join(",",HEADERS));
            for(CSVRecord record:parser) {
                long line=record.getRecordNumber()+1;
                if(line>2001) throw ApiException.bad("В одном файле допускается не более 2000 записей");
                try {
                    if(record.size()!=HEADERS.length) throw ApiException.bad("Неверное количество столбцов");
                    String code=record.get("code").trim();
                    if(!codes.add(code)) throw ApiException.bad("Код повторяется в файле: "+code);
                    String personal=record.get("personal").trim();
                    if(!Set.of("true","false").contains(personal)) throw ApiException.bad("personal должен быть true или false");
                    Set<String> tags=new LinkedHashSet<>();
                    if(!record.get("tags").isBlank()) for(String tag:record.get("tags").split("\\|",-1)) {
                        if(tag.isBlank()) throw ApiException.bad("Пустой тег");tags.add(tag.trim());
                    }
                    Api.BookingWrite r=new Api.BookingWrite(code,UUID.fromString(record.get("memberId").trim()),
                        record.get("trainingName"),record.get("trainerName"),LocalDate.parse(record.get("trainingDate").trim()),
                        LocalTime.parse(record.get("startTime").trim()),Integer.parseInt(record.get("durationMinutes").trim()),
                        BookingStatus.valueOf(record.get("status").trim()),record.get("category"),Boolean.valueOf(personal),tags,null);
                    var violations=validator.validate(r);
                    if(!violations.isEmpty()) throw ApiException.bad(violations.stream().map(v->v.getPropertyPath()+": "+v.getMessage()).sorted().findFirst().orElse("Неверные данные"));
                    Member m=members.findByUuid(r.memberId()).orElseThrow(()->ApiException.bad("Неизвестный UUID клиента"));
                    if(!m.active) throw ApiException.bad("Клиент отключен");
                    var old=bookings.findByCode(code);
                    if(old.isPresent() && mode==Api.ImportMode.NEW_ONLY) throw ApiException.bad("Код уже существует (режим только новых записей)");
                    if(old.isPresent() && old.get().archived) throw ApiException.bad("Сначала восстановите существующую запись из архива");
                    BookingService.validateSchedule(old.orElseGet(Booking::new),r);
                    valid.add(new Row(line,r));
                } catch(ApiException e) { errors.add(new Api.CsvError(line,e.getMessage())); }
                  catch(IllegalArgumentException | java.time.DateTimeException e) { errors.add(new Api.CsvError(line,"Неверный UUID, дата, время, число или статус")); }
            }
            if(valid.isEmpty() && errors.isEmpty()) throw ApiException.bad("В файле нет записей");
        } catch(IOException | UncheckedIOException e) { throw ApiException.bad("Некорректный CSV: проверьте кавычки и разделитель — запятую"); }
        return new Parsed(valid,errors);
    }
    @Transactional public byte[] export(BookingQuery query,String sort) {
        StringWriter out=new StringWriter();out.write('\uFEFF');
        try(CSVPrinter printer=new CSVPrinter(out,CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())) {
            for(var b:service.export(query,sort)) printer.printRecord(b.code(),b.memberId(),safe(b.trainingName()),safe(b.trainerName()),
                b.trainingDate(),b.startTime(),b.durationMinutes(),b.status(),safe(b.category()),b.personal(),safe(String.join("|",new TreeSet<>(b.tags()))));
        } catch(IOException impossible) { throw new IllegalStateException(impossible); }
        audit.record("CSV_EXPORT","BOOKING",null,"Экспорт с учетом фильтра");
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
    /** Prevent spreadsheet formula execution on opening exported text cells. */
    public static String safe(String value) {
        if(value!=null && !value.isEmpty() && "=+-@\t\r\n".indexOf(value.charAt(0))>=0) return "'"+value;
        return value;
    }
}
