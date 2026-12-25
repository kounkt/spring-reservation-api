package jp.chiero.reservation;

/** 予約の決まりに合わない（400）。 */
class BadReservationException extends RuntimeException {
    BadReservationException(String message) {
        super(message);
    }
}
