package com.hamburgueria;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HamburgueriaApplication {

    public static void main(String[] args) {
        SpringApplication.run(HamburgueriaApplication.class, args);
    }
}
