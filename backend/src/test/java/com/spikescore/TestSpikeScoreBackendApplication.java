package com.spikescore;

import org.springframework.boot.SpringApplication;

public class TestSpikeScoreBackendApplication {

	public static void main(String[] args) {
		SpringApplication.from(SpikeScoreBackendApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
