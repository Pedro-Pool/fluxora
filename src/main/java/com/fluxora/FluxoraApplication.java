package com.fluxora;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FluxoraApplication {

    public static void main(String[] args){
        SpringApplication.run(FluxoraApplication.class, args);
    }
}

