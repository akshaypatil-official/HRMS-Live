package com.org.ServiceImpl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.org.Entity.Role;
import com.org.Entity.User;
import com.org.Repository.EmployeeRepository;
import com.org.Repository.RoleRepository;
import com.org.Service.EmployeeService;


@Service
public class EmployeeServiceImpl implements EmployeeService {

	private final EmployeeRepository empRepository;

    private final RoleRepository roleRepository;
	
    EmployeeServiceImpl(EmployeeRepository empRepository, RoleRepository roleRepository) {
        this.empRepository = empRepository;
        this.roleRepository = roleRepository;
    }
	
	@Override
    public List<User> getEmployeesByKeyword(String keyword) {
        if (keyword != null && !keyword.trim().isEmpty()) {
            return empRepository.findByFirstNameContainingIgnoreCase(keyword);
        }
        return empRepository.findAll();
    }


	@Override
    public void deleteEmployee(Long user_id) {
        empRepository.executeDelete(user_id);
    }
	
	@Override
	public User getUserById(Long user_id) {
	    return empRepository.findById(user_id)
	        .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + user_id));
	}

	@Override
	public void updateEmployee(Long user_id, User user, Long roleId) {
		User existingUser = empRepository.findById(user_id)
		        .orElseThrow(() -> new IllegalArgumentException("User not found with ID: " + user_id));
		   
		    existingUser.setFirstName(user.getFirstName());
		    existingUser.setLastName(user.getLastName());
		    existingUser.setEmail(user.getEmail());
		    existingUser.setPhoneNo(user.getPhoneNo());
		    existingUser.setDesignation(user.getDesignation());
		    existingUser.setDob(user.getDob());
		    existingUser.setDoj(user.getDoj());
		    existingUser.setAadharNO(user.getAadharNO());
		    existingUser.setAddress(user.getAddress());
		    existingUser.setPanCardNo(user.getPanCardNo());
		    existingUser.setGender(user.getGender());
		    if (roleId != null) {
		        Role selectedRole = roleRepository.findById(roleId)
		            .orElseThrow(() -> new IllegalArgumentException("Role not found with ID: " + roleId));
		        existingUser.getRoles().clear(); 
		        existingUser.getRoles().add(selectedRole);
		    } else if (user.getRoles() != null && !user.getRoles().isEmpty()) {
		        existingUser.getRoles().clear();
		        existingUser.getRoles().addAll(user.getRoles());
		    }
		 
		    empRepository.save(existingUser);
		}
}
