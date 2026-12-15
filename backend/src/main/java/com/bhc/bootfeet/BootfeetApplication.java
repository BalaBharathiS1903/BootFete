package com.bhc.bootfeet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class BootfeetApplication {

    public static void main(String[] args) {
        SpringApplication.run(BootfeetApplication.class, args);
    }
}
