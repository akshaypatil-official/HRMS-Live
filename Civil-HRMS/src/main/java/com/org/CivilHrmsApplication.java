package com.org;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.org.Entity.Company;
import com.org.Repository.CompanyRepository;

@SpringBootApplication
@EnableScheduling
public class CivilHrmsApplication {

	public static void main(String[] args) {
		SpringApplication.run(CivilHrmsApplication.class, args);
	}
	
	@Bean
	public CommandLineRunner initData(CompanyRepository companyRepo) {
	    return args -> {
	       
	        if (!companyRepo.existsByName("Civil Deck Infraprojects Pvt Ltd")) {
	            companyRepo.save(new Company("Civil Deck Infraprojects Pvt Ltd"));
	        }
	        if (!companyRepo.existsByName("Gawali Engineering And Company")) {
	            companyRepo.save(new Company("Gawali Engineering And Company"));
	        }
	    };
	}


}
