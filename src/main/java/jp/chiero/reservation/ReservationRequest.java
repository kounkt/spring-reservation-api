package jp.chiero.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record ReservationRequest(
        @NotNull(message = "部屋を選んでください") Long roomId,
        @NotBlank(message = "お名前を入れてください")
        @Size(max = 50, message = "お名前は50文字までです") String bookedBy,
        @NotNull(message = "開始の時刻を入れてください") LocalDateTime startAt,
        @NotNull(message = "終了の時刻を入れてください") LocalDateTime endAt) {
}
