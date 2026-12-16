package com.ayushstwt.supportdesk;

import org.springframework.boot.SpringApplication;

public class TestSupportdeskAiApplication {

	public static void main(String[] args) {
		SpringApplication.from(SupportdeskAiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
