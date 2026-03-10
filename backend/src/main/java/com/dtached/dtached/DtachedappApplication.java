package com.dtached.dtached;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DtachedappApplication {

    public static void main(String[] args) {
        SpringApplication.run(DtachedappApplication.class, args);
    }

}
