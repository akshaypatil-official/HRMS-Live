package com.org.Controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.org.DTO.LeaveBalanceSummaryDTO;
import com.org.Entity.Leave;
import com.org.Entity.User;
import com.org.Repository.LeaveRepository;
import com.org.Service.LeaveService;
import com.org.Service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
public class EmployeeLeaveController{

	private final LeaveService leaveService;
    private final UserService userService;
    private final LeaveRepository leaveRepo;
    
    private static final Map<String, Integer> balances = new HashMap<>();
    static {
        balances.put("SL", 3);
        balances.put("EL", 7);
        balances.put("SPL", 1);
        balances.put("CO", 2);
        balances.put("PL", 15);
    }

    // 2. Fixed Constructor: Removed 'void' and matched the class name
    public EmployeeLeaveController(LeaveService leaveService, UserService userService,LeaveRepository leaveRepo) {
        this.leaveService = leaveService;
        this.userService = userService;
        this.leaveRepo = leaveRepo;
    }

    @GetMapping("/leaveform")
    public String showAppliedLeavePage(Model model, Principal principal, HttpSession session) {
        Long loggedInUserId = null;
        String fullName = "";

        // 1. Get logged-in user details (ID and Full Name)
        if (principal != null) {
            User emp = userService.getUserByEmail(principal.getName());
            if (emp != null) {
                loggedInUserId = emp.getUser_id();
                
                String first = emp.getFirstName() != null ? emp.getFirstName().trim() : "";
                if (!first.isEmpty()) {
                    first = first.substring(0, 1).toUpperCase() + first.substring(1).toLowerCase();
                }
                
                String last = emp.getLastName() != null ? emp.getLastName().trim() : "";
                if (!last.isEmpty()) {
                    last = last.substring(0, 1).toUpperCase() + last.substring(1).toLowerCase();
                }
                
                fullName = (first + " " + last).trim();
            }
        } else if (session.getAttribute("userId") != null) {
            loggedInUserId = (Long) session.getAttribute("userId");
        }

        // 2. Fetch mapped leave counts for the 5 summary cards
        if (loggedInUserId != null) {
            LeaveBalanceSummaryDTO summary = leaveService.getLeaveSummaryForEmployee(loggedInUserId);
            model.addAttribute("leaveBalance", summary);
            
            // NEW: Fetch only the logged-in user's leave applications from database
            List<Leave> personalLeaves = leaveService.getLeavesByUserId(loggedInUserId);
            model.addAttribute("personalLeaves", personalLeaves);
        } else {
            model.addAttribute("leaveBalance", new LeaveBalanceSummaryDTO());
            model.addAttribute("personalLeaves", new ArrayList<>()); // Empty list if no user session
        }

        model.addAttribute("leaveRequest", new Object());
        model.addAttribute("loggedInEmployeeName", fullName);
        model.addAttribute("employees", userService.findAll());

        return "LeaveForm";
    }

    @PostMapping("/appliedLeave")
    public String handleLeaveApplication(
            @RequestParam("employeeName") String employeeName,
            @RequestParam("leaveType") String leaveType,
            @RequestParam("fromDate") String fromDateStr,
            @RequestParam("toDate") String toDateStr,
            @RequestParam("totalDays") int totalDays,
            @RequestParam("leaveReason") String leaveReason,
            @RequestParam(value = "userId", required = false) Long userId,          
            @RequestParam(value = "timesheetId", required = false) Long timesheetId,
            HttpSession session,
            Principal principal, // २. येथे Principal पॅरामीटर जोडला आहे
            RedirectAttributes redirectAttributes) {

        try {
            // ३. लॉगिन सेशन किंवा Principal मधून युजरची ID काढणे
        	User loggedInUser = (User) session.getAttribute("loggedInUser");
        	if (loggedInUser != null) {
        	    userId = loggedInUser.getUser_id();
        	} else if (principal != null) {
        	    User currentUser = userService.findByEmail(principal.getName());
        	    if (currentUser != null) {
        	        userId = currentUser.getUser_id();
        	    }
        	}

            leaveService.saveLeaveApplication(
                employeeName.trim(), leaveType, fromDateStr, toDateStr, totalDays, leaveReason, userId, timesheetId
            );
            redirectAttributes.addFlashAttribute("successMessage", "Leave applied successfully!");
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("errorMessage", "Error submitting leave: " + e.getMessage());
        }

        return "redirect:/leaveform"; 
    }
    
    @DeleteMapping("leaves/{id}")
    public ResponseEntity<?> cancelLeave(@PathVariable Long id, Principal principal, HttpSession session) {
        // 1. Check if the leave application exists
        Optional<Leave> leaveOptional = leaveRepo.findById(id);
        if (leaveOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("success", false, "message", "Leave record not found."));
        }

        Leave leave = leaveOptional.get();

        // 2. Security Check: Only allow deletion if the status is strictly Pending
        if (leave.getStatus() == null || !leave.getStatus().equalsIgnoreCase("Pending")) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", "Only pending leave requests can be cancelled."));
        }

        // 3. Execute database deletion
        try {
        	leaveRepo.delete(leave);
            return ResponseEntity.ok(Map.of("success", true, "message", "Leave application cancelled successfully."));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "message", "Database error occurred during cancellation."));
        }
    }
    
    @GetMapping("/search-employee-leaves")
    public ResponseEntity<?> searchEmployeeData(@RequestParam("name") String name) {
        Map<String, Object> response = new HashMap<>();
        
        // 1. Find user by typing parameter matching first name strings
        Optional<User> userOpt = userService.findByFirstNameOrLastName(name);
        
        if (userOpt.isEmpty()) {
            response.put("success", false);
            response.put("message", "Employee not found with name: " + name);
            return ResponseEntity.status(404).body(response);
        }

        User user = userOpt.get();
        Long userId = user.getUser_id();
        
        // Construct full display name cleanly
        String lastNameStr = user.getLastName() != null ? user.getLastName().trim() : "";
        String fullEmployeeName = (user.getFirstName().trim() + " " + lastNameStr).trim();

        // 2. Fetch live metric balances for the 5 dashboard UI cards
        LeaveBalanceSummaryDTO summary = leaveService.getLeaveSummaryForEmployee(userId);
        
        // 3. Fetch all applied leaves history list for the layout table matching this user
        List<Leave> appliedLeaves = leaveService.getLeavesByUserId(userId);

        // 4. Return combined package back to the frontend fetch agent
        response.put("success", true);
        response.put("employeeName", fullEmployeeName);
        response.put("balances", summary);
        response.put("leaves", appliedLeaves);

        return ResponseEntity.ok(response);
    }
}
