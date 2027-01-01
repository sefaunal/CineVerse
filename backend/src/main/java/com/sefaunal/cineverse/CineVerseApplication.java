package com.sefaunal.cineverse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * @author github.com/sefaunal
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CineVerseApplication {

    public static void main(String[] args) {
        SpringApplication.run(CineVerseApplication.class, args);
    }
}
