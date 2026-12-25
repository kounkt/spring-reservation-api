package jp.chiero.reservation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
class ReservationRepository {

    private final JdbcClient db;

    ReservationRepository(JdbcClient db) {
        this.db = db;
    }

    List<Room> rooms() {
        return db.sql("select id, name, capacity from room order by id").query(Room.class).list();
    }

    /**
     * 部屋の行に鍵をかける。同じ部屋の予約は、前の処理が終わるまでここで待つ。
     * 別の部屋の予約は待たない。
     */
    boolean lockRoom(long roomId) {
        return db.sql("select id from room where id = :id for update")
                .param("id", roomId).query(Long.class).optional().isPresent();
    }

    /** 時間が重なる予約が在るか。前の終了と次の開始が同じ時刻なら、重なりではない。 */
    boolean overlaps(long roomId, LocalDateTime start, LocalDateTime end) {
        return db.sql("""
                        select count(*) from reservation
                        where room_id = :room and start_at < :end and end_at > :start
                        """)
                .param("room", roomId).param("start", start).param("end", end)
                .query(Long.class).single() > 0;
    }

    Reservation insert(ReservationRequest r) {
        var key = new GeneratedKeyHolder();
        var name = r.bookedBy().strip();
        db.sql("""
                        insert into reservation (room_id, booked_by, start_at, end_at)
                        values (:room, :by, :start, :end)
                        """)
                .param("room", r.roomId()).param("by", name)
                .param("start", r.startAt()).param("end", r.endAt())
                .update(key, "id");
        return new Reservation(key.getKeyAs(Long.class), r.roomId(), name, r.startAt(), r.endAt());
    }

    List<Reservation> on(long roomId, LocalDate date) {
        return db.sql("""
                        select id, room_id, booked_by, start_at, end_at from reservation
                        where room_id = :room and start_at >= :from and start_at < :to
                        order by start_at
                        """)
                .param("room", roomId)
                .param("from", date.atStartOfDay()).param("to", date.plusDays(1).atStartOfDay())
                .query(Reservation.class).list();
    }

    Optional<Reservation> find(long id) {
        return db.sql("select id, room_id, booked_by, start_at, end_at from reservation where id = :id")
                .param("id", id).query(Reservation.class).optional();
    }

    boolean delete(long id) {
        return db.sql("delete from reservation where id = :id").param("id", id).update() == 1;
    }
}
