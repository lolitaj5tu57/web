package com.quitters;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class QuittersApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuittersApplication.class, args);
    }

}
