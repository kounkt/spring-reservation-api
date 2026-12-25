package jp.chiero.reservation;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 失敗した時の返事を、同じ形（messages の一覧）にそろえる。 */
@RestControllerAdvice
class ApiErrors {

    record Body(List<String> messages) {
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body rule(BadReservationException e) {
        return new Body(List.of(e.getMessage()));
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body input(MethodArgumentNotValidException e) {
        return new Body(e.getFieldErrors().stream().map(f -> f.getDefaultMessage()).sorted().toList());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Body unreadable(Exception e) {
        return new Body(List.of("送られた内容を読み取れません。日時は 2027-01-12T10:00 の形で送ってください"));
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
}
