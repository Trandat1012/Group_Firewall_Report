package com.gymmanagement.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GymApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(GymApiApplication.class, args);
    }
}
 