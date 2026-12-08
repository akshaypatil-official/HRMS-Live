package com.org.Controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.org.Entity.Role;
import com.org.Entity.User;
import com.org.Repository.EmployeeRepository;
import com.org.Repository.RoleRepository;
import com.org.Service.EmployeeService;



@Controller
@RequestMapping("/employees")
public class EmployeeController {

	private final  EmployeeRepository empRepository;
	
	private final EmployeeService employeeService;

	private final RoleRepository roleRepository;

    EmployeeController(EmployeeService employeeService, EmployeeRepository empRepository, RoleRepository roleRepository) {
        this.employeeService = employeeService;
        this.empRepository = empRepository;
        this.roleRepository = roleRepository;
    }
	
    @GetMapping
    public String showEmployeeList(Model model, @RequestParam(value = "keyword", required = false) String keyword) {
        
        List<User> listEmployees;
        if (keyword != null && !keyword.isEmpty()) {
            listEmployees = empRepository.findByFirstNameContainingIgnoreCase(keyword);
        } else {
            listEmployees = empRepository.findAll();
        }
        model.addAttribute("listEmployees", listEmployees);
        model.addAttribute("keyword", keyword);
        model.addAttribute("allRoles", roleRepository.findAll()); 
        
        return "employeelist"; 
    }

	
	@GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable("id") Long user_id, Model model) {
        User employee = employeeService.getUserById(user_id); 
        List<Role> roles = roleRepository.findAll(); 
        
        model.addAttribute("employee", employee);
        model.addAttribute("allRoles", roles); 
        return "edit-employee"; 
    }

    @PostMapping("/update/{id}")
    public String updateEmployee(@PathVariable("id") Long user_id, 
                                 @ModelAttribute("user") User user,
                                 @RequestParam(value = "roleId", required = false) Long roleId) {
        employeeService.updateEmployee(user_id, user, roleId);
        return "redirect:/employees"; 
    }
	
	
	@GetMapping("/delete/{user_id}")
	public String deleteEmployee(@PathVariable("user_id") Long user_id) {
	    employeeService.deleteEmployee(user_id);
	    return "redirect:/employees";
	}
} 
