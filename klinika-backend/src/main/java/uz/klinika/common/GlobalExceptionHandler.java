package uz.klinika.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import uz.klinika.storage.StorageException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
@lombok.RequiredArgsConstructor
public class GlobalExceptionHandler {

    /** Kutilmagan server xatolari admin "Tizim" sahifasidagi xatolar jurnaliga ham tushadi (16.6). */
    private final uz.klinika.errorlog.ErrorLogService errorLog;

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), req);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> conflict(ConflictException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), req);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> badRequest(BadRequestException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), req);
    }

    /** Bitta maydon xatosi (16.9): xabar ham umumiy, ham o'sha maydon ostida ko'rinadi. */
    @ExceptionHandler(FieldException.class)
    public ResponseEntity<ApiError> field(FieldException ex, HttpServletRequest req) {
        String message = I18n.tr(ex.getMessage(), I18n.fromHeader(req));
        return ResponseEntity.badRequest().body(new ApiError(Instant.now(), 400, "Bad Request", message,
                req.getRequestURI(), Map.of(ex.getField(), message)));
    }

    /** Pochta serveri kabi tashqi xizmat ishlamayapti: foydalanuvchi keyinroq urinib ko'radi. */
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiError> unavailable(ServiceUnavailableException ex, HttpServletRequest req) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req);
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiError> tooMany(TooManyRequestsException ex, HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), req);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiError> forbidden(ForbiddenException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> accessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Bu amal uchun ruxsat yo'q", req);
    }

    /** Parol to'g'ri, email tasdiqlanmagan: frontend error kodiga qarab kod kiritish sahifasini ochadi. */
    @ExceptionHandler(uz.klinika.auth.EmailNotVerifiedException.class)
    public ResponseEntity<ApiError> emailNotVerified(uz.klinika.auth.EmailNotVerifiedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of(HttpStatus.FORBIDDEN.value(),
                uz.klinika.auth.EmailNotVerifiedException.CODE, I18n.tr(ex.getMessage(), I18n.fromHeader(req)), req.getRequestURI()));
    }

    @ExceptionHandler({BadCredentialsException.class, DisabledException.class})
    public ResponseEntity<ApiError> unauthorized(RuntimeException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> fields.putIfAbsent(fe.getField(), I18n.tr(fe.getDefaultMessage())));
        ApiError body = new ApiError(Instant.now(), 400, "Bad Request",
                I18n.tr("Ma'lumotlar noto'g'ri to'ldirilgan"), req.getRequestURI(), fields);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler({
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ApiError> malformed(Exception ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "So'rov noto'g'ri formatda", req);
    }

    /** Baza cheklovi buzilganda (masalan, takroriy email). Zaxira himoya. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> integrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT, "Ma'lumot bazadagi cheklovga zid keladi", req);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> tooLarge(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "Fayl hajmi 10 MB dan oshmasin", req);
    }

    @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ApiError> badUpload(Exception ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Fayl yuborilmagan yoki so'rov noto'g'ri", req);
    }

    /** Fayl ombori (MinIO) ishlamayapti: bu foydalanuvchi xatosi emas, shuning uchun 503. */
    @ExceptionHandler(StorageException.class)
    public ResponseEntity<ApiError> storage(StorageException ex, HttpServletRequest req) {
        log.error("Fayl ombori xatosi: {}", ex.getMessage(), ex.getCause());
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Fayl ombori vaqtincha ishlamayapti. Birozdan keyin urinib ko'ring", req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> noResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Bunday manzil topilmadi", req);
    }

    /** Navbat ekrani (SSE) yopilganda ulanish uziladi: bu xato emas, javob yozib bo'lmaydi. */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void clientDisconnected(HttpServletResponse response) {
        // response parametri Spring'ga "javob shu yerda hal qilindi" degan belgi beradi
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest req) {
        log.error("Kutilmagan xato: {}", req.getRequestURI(), ex);
        errorLog.server(ex, req.getMethod() + " " + req.getRequestURI());
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Serverda kutilmagan xato yuz berdi", req);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest req) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), status.getReasonPhrase(), I18n.tr(message, I18n.fromHeader(req)),
                        req.getRequestURI()));
    }
}
