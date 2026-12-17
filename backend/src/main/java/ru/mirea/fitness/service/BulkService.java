package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.error.ApiException;
import java.util.*;
@Service
public class BulkService {
    private final BookingService bookings;
    public BulkService(BookingService bookings) { this.bookings=bookings; }
    /** Each call enters a separate transaction; one failed UUID cannot roll back successful UUIDs. */
    public Api.BulkResult apply(Api.Bulk request) {
        if(request.action()==Api.BulkAction.STATUS && request.status()==null) throw ApiException.bad("Укажите статус");
        if((request.action()==Api.BulkAction.ADD_TAG || request.action()==Api.BulkAction.REMOVE_TAG) &&
           (request.tag()==null || request.tag().isBlank())) throw ApiException.bad("Укажите тег");
        if(request.tag()!=null && (request.tag().contains("|") || request.tag().contains("\n") || request.tag().contains("\r")))
            throw ApiException.bad("Тег не должен содержать | или перенос строки");
        List<UUID> succeeded=new ArrayList<>();List<Api.OperationError> errors=new ArrayList<>();
        for(UUID id:request.ids()) {
            try { bookings.bulkOne(id,request);succeeded.add(id); }
            catch(ApiException e) { errors.add(new Api.OperationError(id.toString(),e.getMessage())); }
            catch(org.springframework.dao.DataAccessException e) { errors.add(new Api.OperationError(id.toString(),"Конфликт изменения. Обновите запись")); }
        }
        return new Api.BulkResult(succeeded,errors);
    }
}
