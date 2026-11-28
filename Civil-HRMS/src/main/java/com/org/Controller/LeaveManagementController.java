package com.org.Controller;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.org.Entity.Leave;
import com.org.Service.LeaveService;
import com.org.Service.UserService;


@Controller
public class LeaveManagementController {
        
    private final LeaveService leaveService;
    private final UserService userService;

    public LeaveManagementController(LeaveService leaveService, UserService userService) {
        this.leaveService = leaveService;
        this.userService = userService;
    }

    @GetMapping("/leave")
    public String showLeavePage(Model model) {
        // 1. Object la List<Leaves> madhe cast kara
        @SuppressWarnings("unchecked")
        List<Leave> appliedLeaves = (List<Leave>) leaveService.getAllLeaveRequests();
        if (appliedLeaves == null) {
            appliedLeaves = new ArrayList<>();
        }

        // 2. Java Stream madhunach counts kadha
        long pendingCount = appliedLeaves.stream()
                .filter(l -> "PENDING".equalsIgnoreCase(l.getStatus()))
                .count();
        long approvedCount = appliedLeaves.stream()
                .filter(l -> "APPROVED".equalsIgnoreCase(l.getStatus()))
                .count();
        long rejectedCount = appliedLeaves.stream()
                .filter(l -> "REJECTED".equalsIgnoreCase(l.getStatus()))
                .count();

        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("rejectedCount", rejectedCount);
        model.addAttribute("appliedLeaves", appliedLeaves);
        model.addAttribute("leave", leaveService.prepareNewLeaveForm());
        model.addAttribute("employees", leaveService.getAllEmployees());

        return "Leave";
    }
    
    @PostMapping("/saveLeaveBalance")
    public String saveLeaveBalance(
            @RequestParam(value = "user_ids", required = false) List<Long> userIds,
            @RequestParam("leaveType") String leaveType,
            @RequestParam("leaveCredited") Double leaveCredited,
            RedirectAttributes redirectAttributes) {

        if (userIds == null || userIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please select at least one employee.");
            return "redirect:/leave"; 
        }

        leaveService.creditLeaveToEmployees(userIds, leaveType, leaveCredited);
        redirectAttributes.addFlashAttribute("successMessage", "Leave balance updated for " + userIds.size() + " employee(s).");
        return "redirect:/leave"; 
    }
    
    @PostMapping("/admin/update-status") 
    public String updateLeaveStatus(
        @RequestParam("leaveId") Long leaveId, 
        @RequestParam("action") String action, 
        Principal principal, 
        RedirectAttributes redirectAttributes) { 
        
        try { 
            // 🌟 एकाच मेथडला leaveId, action, आणि लॉगिन ईमेल पास करा
            leaveService.updateLeaveStatusAndSync(leaveId, action, principal.getName()); 
            
            if ("APPROVE".equalsIgnoreCase(action)) {
                redirectAttributes.addFlashAttribute("successMessage", "Leave request successfully approved and synced to timesheet!");
            } else {
                redirectAttributes.addFlashAttribute("successMessage", "Leave request successfully rejected!");
            }
            
        } catch (Exception e) { 
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to update leave status: " + e.getMessage()); 
        } 
        return "redirect:/leave"; 
    }
}
