package com.ayushstwt.supportdesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// No user accounts: without this exclusion a default user is created and its password logged
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class SupportdeskAiApplication {

	public static void main(String[] args) {
		SpringApplication.run(SupportdeskAiApplication.class, args);
	}

}
