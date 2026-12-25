package jp.chiero.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 実際にサーバーを起動し、HTTP で送って確かめる。「今」は 2027-01-08 09:00（日本時間）。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReservationApiTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2027-01-08T00:00:00Z"), ZoneId.of("Asia/Tokyo"));
        }
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient db;

    final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void empty() {
        db.sql("delete from reservation").update();
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json").method(method, publisher).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> book(long room, String start, String end) throws Exception {
        return send("POST", "/api/reservations", """
                {"roomId":%d,"bookedBy":"見本 太郎","startAt":"%s","endAt":"%s"}""".formatted(room, start, end));
    }

    long count() {
        return db.sql("select count(*) from reservation").query(Long.class).single();
    }

    @Test
    void 予約すると_その日の一覧に出る() throws Exception {
        var made = book(1, "2027-01-12T10:00", "2027-01-12T11:00");
        assertThat(made.statusCode()).isEqualTo(201);
        var saved = send("GET", made.headers().firstValue("Location").orElseThrow(), null);
        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(saved.body()).isEqualTo(made.body());

        var list = send("GET", "/api/reservations?roomId=1&date=2027-01-12", null);
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat((List<?>) JsonPath.read(list.body(), "$")).hasSize(1);
        assertThat((String) JsonPath.read(list.body(), "$[0].bookedBy")).isEqualTo("見本 太郎");
        assertThat((String) JsonPath.read(list.body(), "$[0].startAt")).startsWith("2027-01-12T10:00");

        var other = send("GET", "/api/reservations?roomId=1&date=2027-01-13", null);
        assertThat((List<?>) JsonPath.read(other.body(), "$")).isEmpty();
    }

    @ParameterizedTest(name = "{0}〜{1} は重なるので断る")
    @CsvSource({"10:00,11:00", "10:30,11:30", "09:30,10:30", "10:15,10:45", "09:00,12:00"})
    void 時間が重なる予約は断る(String start, String end) throws Exception {
        book(1, "2027-01-12T10:00", "2027-01-12T11:00");
        var second = book(1, "2027-01-12T" + start, "2027-01-12T" + end);
        assertThat(second.statusCode()).isEqualTo(409);
        assertThat(second.body()).contains("すでに予約が入っています");
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void 前の終了と同じ時刻からなら入れられる() throws Exception {
        book(1, "2027-01-12T10:00", "2027-01-12T11:00");
        assertThat(book(1, "2027-01-12T11:00", "2027-01-12T12:00").statusCode()).isEqualTo(201);
        assertThat(book(1, "2027-01-12T09:00", "2027-01-12T10:00").statusCode()).isEqualTo(201);
    }

    @Test
    void 別の部屋なら同じ時間でも入れられる() throws Exception {
        book(1, "2027-01-12T10:00", "2027-01-12T11:00");
        assertThat(book(2, "2027-01-12T10:00", "2027-01-12T11:00").statusCode()).isEqualTo(201);
    }

    @Test
    void 同時に20件来ても_入るのは1件だけ() throws Exception {
        var ready = new CountDownLatch(20);
        var go = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 20; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return book(1, "2027-01-12T10:00", "2027-01-12T11:00").statusCode();
                }));
            }
            ready.await();
            go.countDown();
            List<Integer> codes = new ArrayList<>();
            for (var result : results) {
                codes.add(result.get());
            }
            assertThat(codes).filteredOn(c -> c == 201).hasSize(1);
            assertThat(codes).filteredOn(c -> c == 409).hasSize(19);
        }
        assertThat(count()).isEqualTo(1);
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "2027-01-12T11:00,2027-01-12T10:00,終了は開始より後",
            "2027-01-12T10:00,2027-01-12T10:00,終了は開始より後",
            "2027-01-07T10:00,2027-01-07T11:00,過ぎた時刻",
            "2027-01-12T08:30,2027-01-12T09:30,09:00 から 21:00",
            "2027-01-12T20:30,2027-01-12T21:30,09:00 から 21:00",
            "2027-01-12T20:00,2027-01-13T09:30,09:00 から 21:00",
            "2027-01-12T10:00,2027-01-12T14:15,4 時間まで"})
    void 決まりに合わない時は_理由を返して断る(String start, String end, String reason) throws Exception {
        var response = book(1, start, end);
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains(reason);
        assertThat(count()).isZero();
    }

    @Test
    void 上限ちょうどと_開館から閉館の端は入れられる() throws Exception {
        assertThat(book(1, "2027-01-12T09:00", "2027-01-12T13:00").statusCode()).isEqualTo(201);
        assertThat(book(1, "2027-01-12T17:00", "2027-01-12T21:00").statusCode()).isEqualTo(201);
    }

    @Test
    void 空の項目は_まとめて知らせる() throws Exception {
        var response = send("POST", "/api/reservations", "{\"bookedBy\":\"  \"}");
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat((List<?>) JsonPath.read(response.body(), "$.messages")).hasSize(4);
    }

    @ParameterizedTest(name = "開始が {0}")
    @CsvSource({"あした", "2027-02-30T10:00", "2027-01-12T10:00:30", "2027-01-12T10:00:00Z", "2027-01-12T10:00+09:00"})
    void 読み違えそうな日時は断る(String start) throws Exception {
        var response = book(1, start, "2027-01-12T11:00");
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("日本時間");
        assertThat(count()).isZero();
    }

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource({
            "GET,/api/reservations?roomId=1&date=abc,400,date の値",
            "GET,/api/reservations?roomId=abc&date=2027-01-12,400,roomId の値",
            "GET,/api/reservations?roomId=1,400,受け付けられません",
            "DELETE,/api/reservations/abc,400,id の値",
            "GET,/api/reservations/999999,404,その予約はありません",
            "PUT,/api/reservations,405,受け付けられません"})
    void 送り方の誤りも_同じ形で返す(String method, String path, int status, String reason) throws Exception {
        var response = send(method, path, null);
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat((String) JsonPath.read(response.body(), "$.messages[0]")).contains(reason);
    }

    @Test
    void 予約の決まりを_画面に渡す() throws Exception {
        var rules = send("GET", "/api/rules", null);
        assertThat((String) JsonPath.read(rules.body(), "$.open")).startsWith("09:00");
        assertThat((String) JsonPath.read(rules.body(), "$.close")).startsWith("21:00");
        assertThat((Integer) JsonPath.read(rules.body(), "$.maxHours")).isEqualTo(4);
    }

    @Test
    void 無い部屋は_404で返す() throws Exception {
        assertThat(book(99, "2027-01-12T10:00", "2027-01-12T11:00").statusCode()).isEqualTo(404);
    }

    @Test
    void 取り消すと_同じ時間がまた空く() throws Exception {
        var made = book(1, "2027-01-12T10:00", "2027-01-12T11:00");
        int id = JsonPath.read(made.body(), "$.id");
        assertThat(send("DELETE", "/api/reservations/" + id, null).statusCode()).isEqualTo(204);
        assertThat(send("DELETE", "/api/reservations/" + id, null).statusCode()).isEqualTo(404);
        assertThat(book(1, "2027-01-12T10:00", "2027-01-12T11:00").statusCode()).isEqualTo(201);
    }

    @Test
    void 名前に記号があっても_そのまま保存する() throws Exception {
        var response = send("POST", "/api/reservations", """
                {"roomId":1,"bookedBy":"x'); drop table reservation;--","startAt":"2027-01-12T10:00","endAt":"2027-01-12T11:00"}""");
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(count()).isEqualTo(1);
    }
}
