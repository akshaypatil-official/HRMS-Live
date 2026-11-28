package com.org.Service;


import java.util.List;

import com.org.DTO.LeaveBalanceSummaryDTO;
import com.org.Entity.Leave;
import com.org.Entity.Timesheet;
import com.org.Entity.User;

public interface LeaveService {

	Leave prepareNewLeaveForm();
    List<Timesheet> getAllTimesheets();
	List<User> getAllEmployees();
	
	void creditLeaveToEmployees(List<Long> userIds, String leaveType, Double leaveCredited);
	
	LeaveBalanceSummaryDTO getLeaveSummaryForEmployee(Long loggedInUserId);
	
	Leave saveLeaveApplication(String employeeName, String leaveType, String fromDateStr, String toDateStr,
			int totalDays, String leaveReason, Long userId, Long timesheetId);
	long getCountByStatus(String string);
	
	Object getAllLeaveRequests();
	
	void updateLeaveStatus(Long leaveId, String status);
	
	List<Leave> getLeavesByUserId(Long loggedInUserId);
	
	void updateLeaveStatusAndSync(Long leaveId, String action, String name);

	
	
}
