package jp.chiero.reservation;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ReservationApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReservationApplication.class, args);
    }

    /** 「今」の時刻。試験では決まった時刻に差し替える。 */
    @Bean
    Clock clock(ReservationRules rules) {
        return Clock.system(rules.zone());
    }
}
