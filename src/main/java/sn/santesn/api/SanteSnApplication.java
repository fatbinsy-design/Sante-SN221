package sn.santesn.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class SanteSnApplication {

    public static void main(String[] args) {
        SpringApplication.run(SanteSnApplication.class, args);
    }
}
