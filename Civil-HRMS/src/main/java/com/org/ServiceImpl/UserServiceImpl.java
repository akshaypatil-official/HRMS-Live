package com.org.ServiceImpl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.org.DTO.UserRegistrationDto;
import com.org.Entity.Company;
import com.org.Entity.Role;
import com.org.Entity.User;
import com.org.Repository.CompanyRepository;
import com.org.Repository.RoleRepository;
import com.org.Repository.UserRepository;
import com.org.Service.UserService;



@Service
public class UserServiceImpl implements UserService {

    private UserRepository userRepository;
    
    private final RoleRepository roleRepository;
    
    private CompanyRepository companyRepo;

    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository,RoleRepository roleRepository,CompanyRepository companyRepo,@Lazy PasswordEncoder passwordEncoder) {
        super();
        this.userRepository = userRepository;
        this.roleRepository=roleRepository;
        this.companyRepo =companyRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override 
    public User save(UserRegistrationDto dto) {
        Long roleId = Long.parseLong(dto.getRole_Id());
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new IllegalArgumentException("Role ID " + roleId + " not found"));
        
        if (dto.getCompanyId() == null) {
            throw new IllegalArgumentException("Company selection is required.");
        }
        Company company = companyRepo.findById(dto.getCompanyId())
                .orElseThrow(() -> new IllegalArgumentException("Company ID " + dto.getCompanyId() + " not found"));
       
        User user = new User();
        user.setFirstName(dto.getFirstName());
        user.setLastName(dto.getLastName());
        user.setPhoneNo(dto.getPhoneNo());
        user.setDesignation(dto.getDesignation());
        user.setAddress(dto.getAddress());
        user.setGender(dto.getGender());
        user.setEmail(dto.getEmail());
        user.setCompany(company);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setDob(dto.getDob());
        user.setDoj(dto.getDoj());
        List<Role> rolesList = new ArrayList<>();
        rolesList.add(role);
        user.setRoles(rolesList);

        return userRepository.save(user);
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new UsernameNotFoundException("Invalid username or password.");
        }
        return new org.springframework.security.core.userdetails.User(
            user.getEmail(), 
            user.getPassword(), 
            mapRolesToAuthorities(user.getRoles())
        );
    }

    private Collection<? extends GrantedAuthority> mapRolesToAuthorities(Collection<Role> roles) {
        if (roles == null) {
            return new ArrayList<>();
        }
        return roles.stream()
                .filter(role -> role != null && role.getName() != null && !role.getName().trim().isEmpty())
                .map(role -> new SimpleGrantedAuthority(role.getName()))
                .collect(Collectors.toList());
    }
    
    @Override
    public User getUserByEmail(String email) {
      
        User user = userRepository.findByEmail(email);
        
        if (user == null) {
         
            System.out.println("Service: User not found for email: " + email);
        }        
        return user;
    }
    

    @Override
    public String getFirstName() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            String email = auth.getName();
            User user = userRepository.findByEmail(email); 
            if (user != null) {
                return user.getFirstName();
            }
        }
        return "Guest";
    }

    @Override
    public String getLastName() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            String email = auth.getName();
            User user = userRepository.findByEmail(email);
            if (user != null) {
                return user.getLastName();
            }
        }
        return "";
    }

	@Override
	public String getCompanyName(Long user_Id) {
	    return userRepository.findCompanyNameByUser_Id(user_Id); 
	}

	@Override
	public List<User> findAll() {
	    return userRepository.findAll();
	}

	@Override
	public Optional<User> findByFirstNameOrLastName(String name) {
	    if (name == null || name.trim().isEmpty()) {
	        return Optional.empty();
	    }
	    String cleanName = name.trim().replaceAll("\\s+", " ");
	    
	    List<User> users = userRepository.findByFirstNameOrLastName(cleanName);
	    return users.isEmpty() ? Optional.empty() : Optional.of(users.get(0));
	}

	@Override
	public User findByEmail(String email) {
	 
	    return userRepository.findByEmail(email); 
	}

	@Override
	public List<User> getAllActiveUsers() {
		return userRepository.findAll();
	}

	@Override
	public User authenticateUser(String email, String password) {
	    User user = userRepository.findByEmail(email);

	    if (user != null && user.getPassword().equals(password)) {
	        return user;
	    }

	    return null;
	}
}	