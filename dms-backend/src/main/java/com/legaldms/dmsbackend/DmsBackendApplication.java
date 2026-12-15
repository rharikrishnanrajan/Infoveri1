package com.legaldms.dmsbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DmsBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(DmsBackendApplication.class, args);
	}

}
