package com.org.Controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.org.Entity.Timesheet;
import com.org.Service.TimesheetService;
import com.org.Service.UserService;
import com.org.Entity.User; // युझर एंटिटी इम्पोर्ट करा

@Component
public class TimesheetScheduler {

    private final UserService userService;
    private final TimesheetService timesheetService;

    public TimesheetScheduler(UserService userService, TimesheetService timesheetService) {
        this.userService = userService;
        this.timesheetService = timesheetService;
    }
    @Scheduled(cron = "0 59 23 * * *")
    public void autoFillAbsentRecords() {
        LocalDate today = LocalDate.now();
               List<User> activeUsers = userService.getAllActiveUsers(); 

        for (User user : activeUsers) {
            String username = user.getEmail(); 

            boolean isHRUser = user.getRoles() != null && user.getRoles().stream() 
                    .anyMatch(role -> "HR".equalsIgnoreCase(role.getName())); 
            
            if (isHRUser) {
                continue; 
            }

            boolean hasLoggedTime = timesheetService.hasUserLoggedTimeForDate(username, today);
            
            if (!hasLoggedTime) {
                Timesheet absentRecord = new Timesheet();
                absentRecord.setDate(today);
                
                if (today.getDayOfWeek() == java.time.DayOfWeek.SUNDAY) {
                    absentRecord.setStatus("Sunday");
                } else {
                    absentRecord.setStatus("Absent");
                }
                
                absentRecord.setTimeIn(LocalTime.parse("00:00"));  
                absentRecord.setTimeOut(LocalTime.parse("00:00"));
                
                try {
                    timesheetService.saveTimesheet(absentRecord, username);
                } catch (Exception e) {
                   
                    System.err.println("Error saving absent record for: " + username + " -> " + e.getMessage());
                }
            }
        }
    }
}
