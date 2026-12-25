package jp.chiero.reservation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** 日時は日本時間の「分」まで。秒や時差（Z）が付いた物は、読み違えを防ぐため断る。 */
public record ReservationRequest(
        @NotNull(message = "部屋を選んでください") Long roomId,
        @NotBlank(message = "お名前を入れてください")
        @Size(max = 50, message = "お名前は50文字までです") String bookedBy,
        @JsonFormat(pattern = MINUTES, lenient = OptBoolean.FALSE)
        @NotNull(message = "開始の時刻を入れてください") LocalDateTime startAt,
        @JsonFormat(pattern = MINUTES, lenient = OptBoolean.FALSE)
        @NotNull(message = "終了の時刻を入れてください") LocalDateTime endAt) {

    private static final String MINUTES = "uuuu-MM-dd'T'HH:mm";
}
