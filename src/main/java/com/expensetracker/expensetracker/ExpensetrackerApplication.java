package com.expensetracker.expensetracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.rmi.ServerError;

@SpringBootApplication
public class ExpensetrackerApplication {

	public static void main(String[] args) {
        System.err.println("Code Started");

        SpringApplication.run(ExpensetrackerApplication.class, args);

        System.err.println("Code ended");
	}

}
