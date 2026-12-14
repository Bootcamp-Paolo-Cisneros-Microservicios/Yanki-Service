package com.bootcamp.yanki_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class YankiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(YankiServiceApplication.class, args);
    }

}
