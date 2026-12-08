package com.org.ServiceImpl;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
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
        LocalDate today = LocalDate.now();
        boolean isComOff = "Comp Off".equalsIgnoreCase(leaveType) || "Comp Off".equalsIgnoreCase(leaveType);

        for (Long userId : userIds) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found with ID: " + userId));

            if (isComOff) {
                LeaveBalance newComOff = new LeaveBalance();
                newComOff.setEmployee(user);
                newComOff.setLeaveType(leaveType);
                newComOff.setOpeningBalance(0.0);
                newComOff.setLeaveCredited(leaveCredited);
                newComOff.setLeaveUsed(0.0);
                newComOff.setClosingBalance(leaveCredited);
                newComOff.setCreditedDate(today);
                newComOff.setExpiryDate(today.plusMonths(1)); 

                leaveBalanceRepository.save(newComOff);

            } else {
                Optional<LeaveBalance> existingBalanceOpt = leaveBalanceRepository.findByEmployee_User_idAndLeaveType(userId, leaveType);

                if (existingBalanceOpt.isPresent()) {
                    LeaveBalance existingBalance = existingBalanceOpt.get();
                    double opening = existingBalance.getOpeningBalance() != null ? existingBalance.getOpeningBalance() : 0.0;
                    double currentCredited = existingBalance.getLeaveCredited() != null ? existingBalance.getLeaveCredited() : 0.0;
                    double used = existingBalance.getLeaveUsed() != null ? existingBalance.getLeaveUsed() : 0.0;

                    double updatedCredited = currentCredited + leaveCredited;

                    existingBalance.setLeaveCredited(updatedCredited);
                    existingBalance.setClosingBalance((opening + updatedCredited) - used);
                    existingBalance.setCreditedDate(today);

                    leaveBalanceRepository.save(existingBalance);
                } else {
                    LeaveBalance newBalance = new LeaveBalance();
                    newBalance.setEmployee(user);
                    newBalance.setLeaveType(leaveType);
                    newBalance.setOpeningBalance(0.0);
                    newBalance.setLeaveCredited(leaveCredited);
                    newBalance.setLeaveUsed(0.0);
                    newBalance.setClosingBalance(leaveCredited);
                    newBalance.setCreditedDate(today);

                    leaveBalanceRepository.save(newBalance);
                }
            }
        }
    }

    @Override
    public LeaveBalanceSummaryDTO getLeaveSummaryForEmployee(Long loggedInUserId) {
        LeaveBalanceSummaryDTO summary = new LeaveBalanceSummaryDTO();

        if (loggedInUserId == null) {
            return summary;
        }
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
       
        if (userId == null) {
            User defaultUser = userRepository.findByFirstName(employeeName.split(" ")[0])
                    .orElseThrow(() -> new IllegalArgumentException("युझर सापडला नाही: " + employeeName));
            userId = defaultUser.getUser_id();
        }
        final Long finalUserId = userId;
        User user = userRepository.findById(finalUserId)
                .orElseThrow(() -> new IllegalArgumentException("डेटाबेसमध्ये युझर आयडी सापडला नाही: " + finalUserId));

        LocalDate startDate = LocalDate.parse(fromDateStr);
        LocalDate endDate = LocalDate.parse(toDateStr);

        if (leaveRepository.existsOverlappingLeave(finalUserId, startDate, endDate)) {
            throw new IllegalArgumentException("तुम्ही या तारखेसाठी आधीच Leave अप्लाय केली आहे!");
        }

        Timesheet timesheet = null;
        
        if (timesheetId != null) {
            Optional<Timesheet> tsOpt = timesheetRepository.findById(timesheetId);
            if (tsOpt.isPresent()) {
                timesheet = tsOpt.get();
            }
        }        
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
        Leave leave = new Leave();
        leave.setEmployeeName(employeeName);
        leave.setLeaveType(leaveType);
        leave.setStartDate(startDate);
        leave.setEndDate(endDate);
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
        return leaveRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }
	
	@Override
	@Transactional
	public void updateLeaveStatus(Long leaveId, String status) {
	   
	    Leave leaveRequest = leaveRepository.findById(leaveId)
	            .orElseThrow(() -> new RuntimeException("Leave application record not found with ID: " + leaveId));

	    if (!"PENDING".equalsIgnoreCase(leaveRequest.getStatus())) {
	        throw new IllegalStateException("This leave request has already been finalized as: " + leaveRequest.getStatus());
	    }
	    if ("APPROVED".equalsIgnoreCase(status)) {
	        User employee = leaveRequest.getUser();
	        String appliedLeaveType = leaveRequest.getLeaveType(); 
	        double requestedDays = leaveRequest.getTotalDays();

	        LeaveBalance balance = leaveBalanceRepository.findByEmployee_User_idAndLeaveType(employee.getUser_id(), appliedLeaveType)
	                .orElseThrow(() -> new RuntimeException("No leave allocation account found for '" + appliedLeaveType + "' for this employee."));

	        double open = balance.getOpeningBalance() != null ? balance.getOpeningBalance() : 0.0;
	        double credited = balance.getLeaveCredited() != null ? balance.getLeaveCredited() : 0.0;
	        double used = balance.getLeaveUsed() != null ? balance.getLeaveUsed() : 0.0;
	        double currentlyAvailable = (open + credited) - used;

	        if (currentlyAvailable < requestedDays) {
	            throw new IllegalArgumentException("Deduction failed! Employee has only " + currentlyAvailable + " days left for " + appliedLeaveType);
	        }

	        balance.setLeaveUsed(used + requestedDays);
	        leaveBalanceRepository.save(balance);
	    }
	    leaveRequest.setStatus(status.toUpperCase());
	    leaveRepository.save(leaveRequest);
	}


	@Override
	public List<Leave> getLeavesByUserId(Long loggedInUserId) {
	    if (loggedInUserId == null) {
	        return new ArrayList<>();
	    }	   
	    List<Leave> leaves = leaveRepository.findByUserId(loggedInUserId);	    
	    leaves.sort(Comparator.comparing(Leave::getId).reversed());	    
	    return leaves;
	}

	 @Override
	 @Transactional
	 public void updateLeaveStatusAndSync(Long leaveId, String action, String loggedInUsername) {
	    
	     Leave leave = leaveRepository.findById(leaveId)
	         .orElseThrow(() -> new RuntimeException("Leave request not found"));
	     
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

	    	    for (int i = 0; i < totalLeaveDaysRequested; i++) {
	    	        LocalDate currentDate = startDate.plusDays(i);

	    	        if (currentDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
	    	            continue;
	    	        }

	    	        List<Timesheet> existingTimesheets = timesheetRepository.findByUserAndDate(leave.getUser(), currentDate);

	    	        Timesheet timesheet;
	    	        if (existingTimesheets != null && !existingTimesheets.isEmpty()) {
	    	          
	    	            timesheet = existingTimesheets.get(0);
	    	        } else {
	    	            
	    	            timesheet = new Timesheet();
	    	            timesheet.setUser(leave.getUser());
	    	            timesheet.setDate(currentDate);
	    	        }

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
	         
	         leave.setStatus("REJECTED");
	     } else {
	         throw new IllegalArgumentException("Invalid action: " + action);
	     }
	     leaveRepository.save(leave);
	 }

}