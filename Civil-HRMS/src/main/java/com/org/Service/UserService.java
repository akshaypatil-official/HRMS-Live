package com.org.Service;


import java.util.List;
import java.util.Optional;

import org.springframework.security.core.userdetails.UserDetailsService;
import com.org.DTO.UserRegistrationDto;
import com.org.Entity.User;


public interface UserService extends UserDetailsService{
    
	User save(UserRegistrationDto registrationDto);
	
	User getUserByEmail(String email);

	String getFirstName();
    String getLastName();

	String getCompanyName(Long user_Id);

    Object findAll();
	
	User findByEmail(String email);

	List<User> getAllActiveUsers();

	Optional<User> findByFirstNameOrLastName(String name);

	User authenticateUser(String email, String password); 
}
