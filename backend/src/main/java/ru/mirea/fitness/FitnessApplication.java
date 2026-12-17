package ru.mirea.fitness;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(exclude=org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class)
public class FitnessApplication {
    public static void main(String[] args) { SpringApplication.run(FitnessApplication.class, args); }
}
