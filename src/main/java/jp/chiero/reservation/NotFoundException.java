package jp.chiero.reservation;

/** 部屋や予約が見つからない（404）。 */
class NotFoundException extends RuntimeException {
    NotFoundException(String message) {
        super(message);
    }
}
