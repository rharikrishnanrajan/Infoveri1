package com.legaldms.dmsbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// Authentication is entirely JWT-based; exclude Boot's generated in-memory user/password.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class DmsBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(DmsBackendApplication.class, args);
	}

}
