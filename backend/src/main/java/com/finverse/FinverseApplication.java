package com.finverse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FinverseApplication {
    public static void main(String[] args) {
        SpringApplication.run(FinverseApplication.class, args);
    }
}
