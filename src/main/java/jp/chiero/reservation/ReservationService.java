package jp.chiero.reservation;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ReservationService {

    private final ReservationRepository repository;
    private final ReservationRules rules;
    private final Clock clock;

    ReservationService(ReservationRepository repository, ReservationRules rules, Clock clock) {
        this.repository = repository;
        this.rules = rules;
        this.clock = clock;
    }

    List<Room> rooms() {
        return repository.rooms();
    }

    ReservationRules rules() {
        return rules;
    }

    List<Reservation> on(long roomId, LocalDate date) {
        return repository.on(roomId, date);
    }

    Reservation find(long id) {
        return repository.find(id).orElseThrow(() -> new NotFoundException("その予約はありません"));
    }

    /** 決まりを確かめ、部屋に鍵をかけてから、空きを見て、入れる。ここまでが1つの取引。 */
    @Transactional
    Reservation book(ReservationRequest request) {
        rules.check(request.startAt(), request.endAt(), LocalDateTime.now(clock));
        if (!repository.lockRoom(request.roomId())) {
            throw new NotFoundException("その部屋はありません");
        }
        if (repository.overlaps(request.roomId(), request.startAt(), request.endAt())) {
            throw new AlreadyBookedException();
        }
        return repository.insert(request);
    }

    @Transactional
    void cancel(long id) {
        if (!repository.delete(id)) {
            throw new NotFoundException("その予約はありません");
        }
    }
}
