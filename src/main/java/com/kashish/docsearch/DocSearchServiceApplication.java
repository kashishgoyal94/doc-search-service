package com.kashish.docsearch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableCaching
@EnableAsync
public class DocSearchServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocSearchServiceApplication.class, args);
    }
}
