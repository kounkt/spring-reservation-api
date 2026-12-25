package jp.chiero.reservation;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ReservationController {

    private final ReservationService service;

    ReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/rooms")
    List<Room> rooms() {
        return service.rooms();
    }

    /** 画面が、選べる時刻を決めるために読む。 */
    @GetMapping("/rules")
    ReservationRules rules() {
        return service.rules();
    }

    @GetMapping("/reservations")
    List<Reservation> list(@RequestParam("roomId") long roomId, @RequestParam("date") LocalDate date) {
        return service.on(roomId, date);
    }

    @GetMapping("/reservations/{id}")
    Reservation one(@PathVariable("id") long id) {
        return service.find(id);
    }

    @PostMapping("/reservations")
    ResponseEntity<Reservation> book(@Valid @RequestBody ReservationRequest request) {
        var saved = service.book(request);
        return ResponseEntity.created(URI.create("/api/reservations/" + saved.id())).body(saved);
    }

    @DeleteMapping("/reservations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable("id") long id) {
        service.cancel(id);
    }
}
