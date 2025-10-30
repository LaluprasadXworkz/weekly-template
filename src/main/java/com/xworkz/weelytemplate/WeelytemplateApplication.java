package com.xworkz.weelytemplate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class WeelytemplateApplication {

	public static void main(String[] args) {
		SpringApplication.run(WeelytemplateApplication.class, args);
	}

}
