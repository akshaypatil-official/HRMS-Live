package com.org.ServiceImpl;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.org.DTO.LeaveBalanceSummaryDTO;
import com.org.Entity.Leave;
import com.org.Entity.LeaveBalance;
import com.org.Entity.Timesheet;
import com.org.Entity.User;
import com.org.Repository.LeaveBalanceRepository;
import com.org.Repository.LeaveRepository;
import com.org.Repository.TimesheetRepository;
import com.org.Repository.UserRepository;
import com.org.Service.LeaveService;

import jakarta.transaction.Transactional;

@Service
public class LeaveServiceImpl implements LeaveService{

	private final TimesheetRepository timesheetRepository;
	private final UserRepository userRepository;
	private final LeaveBalanceRepository leaveBalanceRepository;
	private final LeaveRepository leaveRepository;
	
	public LeaveServiceImpl(TimesheetRepository timesheetRepository, UserRepository userRepository, LeaveBalanceRepository leaveBalanceRepository, LeaveRepository leaveRepository) {
	    this.timesheetRepository = timesheetRepository;
	    this.userRepository = userRepository;
	    this.leaveBalanceRepository = leaveBalanceRepository;
	    this.leaveRepository = leaveRepository;
	}

    @Override
    public Leave prepareNewLeaveForm() {
        Leave leave = new Leave();
        leave.setTimesheet(new Timesheet()); 
        return leave;
    }

    @Override
    public List<Timesheet> getAllTimesheets() {
        return timesheetRepository.findAll();
    }
    
    @Override
    public List<User> getAllEmployees() {
        return userRepository.findAll();
    }

    @Override
    @Transactional
    public void creditLeaveToEmployees(List<Long> userIds, String leaveType, Double leaveCredited) {
        if (userIds == null || userIds.isEmpty() || leaveCredited == null || leaveCredited <= 0) {
            return;
        }

        for (Long userId : userIds) {
            // Notice: Using findByEmployee_User_idAndLeaveType (or findByEmployee_UserIdAndLeaveType)
            Optional<LeaveBalance> existingBalanceOpt = leaveBalanceRepository.findByEmployee_User_idAndLeaveType(userId, leaveType);

            if (existingBalanceOpt.isPresent()) {
                // Update existing record
                LeaveBalance existingBalance = existingBalanceOpt.get();
                
                double opening = existingBalance.getOpeningBalance() != null ? existingBalance.getOpeningBalance() : 0.0;
                double currentCredited = existingBalance.getLeaveCredited() != null ? existingBalance.getLeaveCredited() : 0.0;
                double used = existingBalance.getLeaveUsed() != null ? existingBalance.getLeaveUsed() : 0.0;

                double updatedCredited = currentCredited + leaveCredited;
                existingBalance.setLeaveCredited(updatedCredited);
                
                // Recalculate closing balance: (Opening + Credited) - Used
                existingBalance.setClosingBalance((opening + updatedCredited) - used);

                leaveBalanceRepository.save(existingBalance);
            } else {
                // Create a new record using setEmployee(user)
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

                LeaveBalance newBalance = new LeaveBalance();
                newBalance.setEmployee(user); // Matches 'private User employee;'
                newBalance.setLeaveType(leaveType);
                newBalance.setOpeningBalance(0.0);
                newBalance.setLeaveCredited(leaveCredited);
                newBalance.setLeaveUsed(0.0);
                newBalance.setClosingBalance(leaveCredited); // Initial closing balance equals credited leave

                leaveBalanceRepository.save(newBalance);
            }
        }
    }

    @Override
    public LeaveBalanceSummaryDTO getLeaveSummaryForEmployee(Long loggedInUserId) {
        LeaveBalanceSummaryDTO summary = new LeaveBalanceSummaryDTO();

        if (loggedInUserId == null) {
            return summary;
        }

        // Fetch all leave balance rows for this employee
        List<LeaveBalance> balances = leaveBalanceRepository.findAllByEmployeeId(loggedInUserId);

        for (LeaveBalance lb : balances) {
            if (lb.getLeaveType() == null || lb.getClosingBalance() == null) {
                continue;
            }

            switch (lb.getLeaveType()) {
                case "Sick":
                    summary.setSickLeave(lb.getClosingBalance());
                    break;
                case "Special":
                    summary.setSpecialLeave(lb.getClosingBalance());
                    break;
                case "Comp Off":
                    summary.setCompOff(lb.getClosingBalance());
                    break;
                case "Earned":
                    summary.setEarnedLeave(lb.getClosingBalance());
                    break;
                case "Paternity":
                    summary.setPaternityLeave(lb.getClosingBalance());
                    break;
            }
        }

        return summary;
    }

    @Override
    @Transactional
    public Leave saveLeaveApplication(String employeeName, String leaveType, String fromDateStr, 
                                      String toDateStr, int totalDays, String leaveReason, 
                                      Long userId, Long timesheetId) {
        
        // 1. युझर चेक करा
        if (userId == null) {
            User defaultUser = userRepository.findByFirstName(employeeName.split(" ")[0])
                    .orElseThrow(() -> new IllegalArgumentException("युझर सापडला नाही: " + employeeName));
            userId = defaultUser.getUser_id();
        }

        final Long finalUserId = userId;
        User user = userRepository.findById(finalUserId)
                .orElseThrow(() -> new IllegalArgumentException("डेटाबेसमध्ये युझर आयडी सापडला नाही: " + finalUserId));

        Timesheet timesheet = null;
        
        if (timesheetId != null) {
            // फ्रंटएंडवरून आलेला आयडी डेटाबेसमध्ये आहे का ते तपासा
            Optional<Timesheet> tsOpt = timesheetRepository.findById(timesheetId);
            if (tsOpt.isPresent()) {
                timesheet = tsOpt.get();
            }
        }
        
        // जर फ्रंटएंडवरून आयडी आला नसेल किंवा तो डेटाबेसमध्ये नसेल, तर नवीन टाईमशीट तयार करा
        if (timesheet == null) {
            timesheet = timesheetRepository.findLatestTimesheetByUserId(userId)
                    .orElseGet(() -> {
                        Timesheet newSheet = new Timesheet();
                        newSheet.setUser(user);
                        newSheet.setDate(LocalDate.now()); 
                        newSheet.setStatus("ACTIVE");
                        return timesheetRepository.save(newSheet); 
                    });
        }

        // 3. डेटा मॅप करा आणि सेव्ह करा
        Leave leave = new Leave();
        leave.setEmployeeName(employeeName);
        leave.setLeaveType(leaveType);
        leave.setStartDate(LocalDate.parse(fromDateStr));
        leave.setEndDate(LocalDate.parse(toDateStr));
        leave.setTotalDays(totalDays);
        leave.setReason(leaveReason);
        leave.setStatus("PENDING"); 
        
        leave.setUser(user);
        leave.setTimesheet(timesheet); 

        return leaveRepository.save(leave);
    }
    
    @Override
    public long getCountByStatus(String status) {
        return leaveRepository.countByStatusIgnoreCase(status);
    }

	@Override
	public Object getAllLeaveRequests() {
		return leaveRepository.findAll();
	}
	
	@Override
	@Transactional
	public void updateLeaveStatus(Long leaveId, String status) {
	    // 1. Fetch the targeted leave request application details
	    Leave leaveRequest = leaveRepository.findById(leaveId)
	            .orElseThrow(() -> new RuntimeException("Leave application record not found with ID: " + leaveId));

	    // 2. Security Check: Prevent double-deductions or reprocessing finalized states
	    if (!"PENDING".equalsIgnoreCase(leaveRequest.getStatus())) {
	        throw new IllegalStateException("This leave request has already been finalized as: " + leaveRequest.getStatus());
	    }

	    // 3. Process balance calculation rules if the admin clicks APPROVE
	    if ("APPROVED".equalsIgnoreCase(status)) {
	        User employee = leaveRequest.getUser();
	        String appliedLeaveType = leaveRequest.getLeaveType(); // Exact string matching your form dropdown options
	        double requestedDays = leaveRequest.getTotalDays();

	        // Find the matching balance ledger row for this specific employee and leave type
	        LeaveBalance balance = leaveBalanceRepository.findByEmployee_User_idAndLeaveType(employee.getUser_id(), appliedLeaveType)
	                .orElseThrow(() -> new RuntimeException("No leave allocation account found for '" + appliedLeaveType + "' for this employee."));

	        // Calculate available balance before committing updates
	        double open = balance.getOpeningBalance() != null ? balance.getOpeningBalance() : 0.0;
	        double credited = balance.getLeaveCredited() != null ? balance.getLeaveCredited() : 0.0;
	        double used = balance.getLeaveUsed() != null ? balance.getLeaveUsed() : 0.0;
	        double currentlyAvailable = (open + credited) - used;

	        // Validation rule check: Reject request if employee lacks enough days
	        if (currentlyAvailable < requestedDays) {
	            throw new IllegalArgumentException("Deduction failed! Employee has only " + currentlyAvailable + " days left for " + appliedLeaveType);
	        }

	        // Apply calculation: Add the requested days to the leaveUsed tracking variable
	        balance.setLeaveUsed(used + requestedDays);
	        leaveBalanceRepository.save(balance);
	    }

	    // 4. Update the final status text tracking inside the leave record
	    leaveRequest.setStatus(status.toUpperCase());
	    leaveRepository.save(leaveRequest);
	}


	 @Override
	    public List<Leave> getLeavesByUserId(Long loggedInUserId) {
	        if (loggedInUserId == null) {
	            return new ArrayList<>();
	        }
	       
	        return leaveRepository.findByUserId(loggedInUserId);
	        
	    }

	 @Override
	 @Transactional
	 public void updateLeaveStatusAndSync(Long leaveId, String action, String loggedInUsername) {
	     
	     // १. सुट्टीचा रेकॉर्ड डेटाबेसमधून काढा
	     Leave leave = leaveRepository.findById(leaveId)
	         .orElseThrow(() -> new RuntimeException("Leave request not found"));
	     
	     // २. लॉगिन असलेल्या ईमेलवरून ॲडमिनचा डेटा काढा
	     User adminUser = userRepository.findByEmail(loggedInUsername);

	     if (adminUser == null) {
	         throw new RuntimeException("Admin user not found with email: " + loggedInUsername);
	     }
	     
	     String adminFullName = adminUser.getFirstName() + " " + adminUser.getLastName();
	     
	     leave.setApprovedByName(adminFullName);
	     leave.setApprovedDate(LocalDate.now());

	     if ("APPROVE".equalsIgnoreCase(action)) {
	    	    leave.setStatus("APPROVED");
	    	    double totalLeaveDaysRequested = (double) leave.getTotalDays();

	    	    LeaveBalance balance = leaveBalanceRepository.findByEmployeeAndLeaveType(leave.getUser(), leave.getLeaveType())
	    	            .orElseThrow(() -> new RuntimeException("Employee balance records not found for this leave type"));

	    	    String timesheetStatus = "Leave";
	    	    String actualLeaveType = leave.getLeaveType();

	    	    if (balance.getClosingBalance() < totalLeaveDaysRequested) {
	    	        timesheetStatus = "Absent";
	    	        actualLeaveType = "UNPAID_LEAVE";
	    	    }

	    	    LocalDate startDate = leave.getStartDate();
	    	    int actualLeaveDaysCount = 0;

	    	    // फक्त एकच लूप वापरा
	    	    for (int i = 0; i < totalLeaveDaysRequested; i++) {
	    	        LocalDate currentDate = startDate.plusDays(i);

	    	        // रविवार असेल तर स्किप करा
	    	        if (currentDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
	    	            continue;
	    	        }

	    	        // त्या तारखेचा आधीचा रेकॉर्ड शोधा
	    	        List<Timesheet> existingTimesheets = timesheetRepository.findByUserAndDate(leave.getUser(), currentDate);

	    	        Timesheet timesheet;
	    	        if (existingTimesheets != null && !existingTimesheets.isEmpty()) {
	    	            // जर आधीच रेकॉर्ड (उदा. Absent) असेल तर पहिला रेकॉर्ड अपडेट करण्यासाठी घ्या
	    	            timesheet = existingTimesheets.get(0);
	    	        } else {
	    	            // जर रेकॉर्ड नसेल तर नवीन ऑब्जेक्ट तयार करा
	    	            timesheet = new Timesheet();
	    	            timesheet.setUser(leave.getUser());
	    	            timesheet.setDate(currentDate);
	    	        }

	    	        // स्टेटस आणि LeaveType अपडेट करा (आधी Absent असेल तरी ते ओव्हरराईट होईल)
	    	        timesheet.setStatus(timesheetStatus);
	    	        timesheet.setLeaveType(actualLeaveType);
	    	        timesheetRepository.save(timesheet);

	    	        actualLeaveDaysCount++;
	    	    }

	    	    if ("Leave".equals(timesheetStatus)) {
	    	        balance.setLeaveUsed(balance.getLeaveUsed() + actualLeaveDaysCount);
	    	        balance.setClosingBalance(balance.getClosingBalance() - actualLeaveDaysCount);
	    	        leaveBalanceRepository.save(balance);
	    	    }
	
	     } else if ("REJECT".equalsIgnoreCase(action) || "REJECTED".equalsIgnoreCase(action)) {
	         // जर ॲक्शन REJECT असेल तर फक्त स्टेटस अपडेट करा
	         leave.setStatus("REJECTED");
	     } else {
	         throw new IllegalArgumentException("Invalid action: " + action);
	     }

	     // ६. फायनल सुट्टीचा डेटा सेव्ह करा
	     leaveRepository.save(leave);
	 }

}