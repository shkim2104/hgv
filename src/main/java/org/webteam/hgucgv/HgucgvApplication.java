package org.webteam.hgucgv;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.webteam.hgucgv.payment.service.PaymentService;

@SpringBootApplication
public class HgucgvApplication {

    public static void main(String[] args) {
        SpringApplication.run(HgucgvApplication.class, args);
    }

    // 앱 시작 시 시연용 공연/좌석 데이터를 DB 에 넣는다 if문을 사용해서 data가 비어있을때만 사용한다. 끄려면 app.demo-seed=false
    @Bean
    ApplicationRunner demoSeed(PaymentService paymentService,
                               @Value("${app.demo-seed:true}") boolean enabled) {
        return args -> {
            if (enabled) {
                paymentService.seedDemoData();
            }
        };
    }
}
