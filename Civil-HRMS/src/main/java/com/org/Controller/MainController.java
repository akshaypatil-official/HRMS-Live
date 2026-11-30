package com.org.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.org.Entity.User;
import com.org.Service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
@CrossOrigin
public class MainController {

	private final UserService userService;

    MainController(UserService userService) {
        this.userService = userService;
    }
	
    @GetMapping("/login")
    public String showLoginPage() {
        return "login"; // तुमच्या templates फोल्डरमधील login.html फाईलचे नाव (एक्सटेंशनशिवाय)
    }

    @PostMapping("/login")
    public String handleLogin(@RequestParam("email") String email,
                              @RequestParam("password") String password,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        User user = userService.authenticateUser(email, password);
        if (user != null) {
            session.setAttribute("loggedInUser", user);
            return "redirect:/timesheets";
        } else {
            redirectAttributes.addFlashAttribute("errorMessage", "Invalid email or password!");
            return "redirect:/login";
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login?logout=true";
    }
}
