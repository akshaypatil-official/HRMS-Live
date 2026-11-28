package com.org.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpSession;

@Controller
@CrossOrigin
public class MainController {

	@GetMapping("/login")
	public String login() {
	    return "login"; 
	}

	 @GetMapping("/logout")
	    public String logout(HttpSession session) {
	        session.invalidate(); 
	        return "redirect:/login?logout=true";
	    }
}
