package jp.chiero.reservation;

import java.time.LocalDateTime;

public record Reservation(long id, long roomId, String bookedBy, LocalDateTime startAt, LocalDateTime endAt) {
}
