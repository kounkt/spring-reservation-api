package jp.chiero.reservation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 予約の決まり。値は application.properties で変えられる。 */
@ConfigurationProperties("reservation")
public record ReservationRules(LocalTime open, LocalTime close, int maxHours, ZoneId zone) {

    /** 決まりに合わない時は、利用者に見せる理由つきで断る。 */
    void check(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        if (!start.isBefore(end)) {
            throw new BadReservationException("終了は開始より後の時刻にしてください");
        }
        if (start.isBefore(now)) {
            throw new BadReservationException("過ぎた時刻は予約できません");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())
                || start.toLocalTime().isBefore(open)
                || end.toLocalTime().isAfter(close)) {
            throw new BadReservationException("予約できるのは %s から %s までです".formatted(open, close));
        }
        if (Duration.between(start, end).compareTo(Duration.ofHours(maxHours)) > 0) {
            throw new BadReservationException("1回の予約は %d 時間までです".formatted(maxHours));
        }
    }
}
