package ru.mirea.fitness.error;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import java.time.Instant;
import java.util.*;
@RestControllerAdvice
public class Errors {
    private static final Logger log=LoggerFactory.getLogger(Errors.class);
    public static ApiError body(int status,String message,HttpServletRequest r,Map<String,String> fields) {
        return new ApiError(Instant.now(),status,message,r.getRequestURI(),String.valueOf(r.getAttribute("correlationId")),fields);
    }
    private ResponseEntity<ApiError> response(HttpStatus status,String message,HttpServletRequest r,Map<String,String> fields) {
        return ResponseEntity.status(status).body(body(status.value(),message,r,fields));
    }
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException e,HttpServletRequest r) { return response(e.status,e.getMessage(),r,Map.of()); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException e,HttpServletRequest r) {
        Map<String,String> fields=new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f->fields.putIfAbsent(f.getField(),f.getDefaultMessage()));
        return response(HttpStatus.BAD_REQUEST,"Проверьте поля запроса",r,fields);
    }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,MissingServletRequestPartException.class,
            ConstraintViolationException.class,HandlerMethodValidationException.class,IllegalArgumentException.class})
    ResponseEntity<ApiError> bad(Exception e,HttpServletRequest r) { return response(HttpStatus.BAD_REQUEST,"Неверный формат или параметры запроса",r,Map.of()); }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> large(Exception e,HttpServletRequest r) { return response(HttpStatus.BAD_REQUEST,"CSV не должен превышать 2 МБ",r,Map.of()); }
    @ExceptionHandler({ObjectOptimisticLockingFailureException.class,PessimisticLockingFailureException.class})
    ResponseEntity<ApiError> version(Exception e,HttpServletRequest r) { return response(HttpStatus.CONFLICT,"Запись изменена. Обновите данные",r,Map.of()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrity(Exception e,HttpServletRequest r) { return response(HttpStatus.CONFLICT,"Нарушена уникальность или связь данных",r,Map.of()); }
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> denied(Exception e,HttpServletRequest r) { return response(HttpStatus.FORBIDDEN,"Недостаточно прав",r,Map.of()); }
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> notFound(Exception e,HttpServletRequest r) { return response(HttpStatus.NOT_FOUND,"Ресурс не найден",r,Map.of()); }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError> method(Exception e,HttpServletRequest r) { return response(HttpStatus.METHOD_NOT_ALLOWED,"Метод не поддерживается",r,Map.of()); }
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError> media(Exception e,HttpServletRequest r) { return response(HttpStatus.BAD_REQUEST,"Неверный Content-Type",r,Map.of()); }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception e,HttpServletRequest r) {
        log.error("Request failed, correlationId={}",r.getAttribute("correlationId"),e);
        return response(HttpStatus.INTERNAL_SERVER_ERROR,"Внутренняя ошибка. Сообщите администратору correlationId",r,Map.of());
    }
}
