package jp.chiero.reservation;

/** その時間には先の予約がある（409）。 */
class AlreadyBookedException extends RuntimeException {
    AlreadyBookedException() {
        super("その時間は、すでに予約が入っています");
    }
}
