package com.palgam;

import org.springframework.boot.SpringApplication;

public class TestPalgamApplication {

	public static void main(String[] args) {
		SpringApplication.from(PalgamApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
