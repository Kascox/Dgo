package com.kascox.dgo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class DgoApplication {

	public static void main(String[] args) {
       String apiKey = System.getenv("DASHSCOPE_API_KEY");
       System.out.println(apiKey);
	}
}
