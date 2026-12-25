package jp.chiero.reservation;

import java.util.List;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** 失敗した時の返事を、同じ形（messages の一覧）にそろえる。 */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    record Body(List<String> messages) {
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body rule(BadReservationException e) {
        return new Body(List.of(e.getMessage()));
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.NOT_FOUND)
    Body missing(NotFoundException e) {
        return new Body(List.of(e.getMessage()));
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.CONFLICT)
    Body booked(AlreadyBookedException e) {
        return new Body(List.of(e.getMessage()));
    }

    /** Spring が見つけた誤り（入力の形、送り方など）も、ここで同じ形にする。 */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return new ResponseEntity<>(new Body(messages(e, status)), headers, status);
    }

    private static List<String> messages(Exception e, HttpStatusCode status) {
        return switch (e) {
            case MethodArgumentNotValidException invalid ->
                    invalid.getFieldErrors().stream().map(f -> f.getDefaultMessage()).sorted().toList();
            case HttpMessageNotReadableException unreadable ->
                    List.of("送られた内容を読み取れません。日時は 2030-01-15T10:00 の形（日本時間）で送ってください");
            case TypeMismatchException mismatch ->
                    List.of("%s の値を読み取れません".formatted(mismatch.getPropertyName()));
            default -> List.of("この送り方では受け付けられません（%d）".formatted(status.value()));
        };
    }
}
