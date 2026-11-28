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

    // दररोज रात्री 11:59:00 PM वाजता रन होईल
    @Scheduled(cron = "0 59 23 * * *")
    public void autoFillAbsentRecords() {
        LocalDate today = LocalDate.now();
               List<User> activeUsers = userService.getAllActiveUsers(); // सुधारणा

        for (User user : activeUsers) {
            String username = user.getEmail(); // किंवा user.getUsername() जे तुम्ही वापरत असाल

            // २. HR रोल चेक करा - जर HR असेल तर त्याला एब्सेंट लावू नका, थेट पुढच्या युझरकडे जा
            boolean isHRUser = user.getRoles() != null && user.getRoles().stream() 
                    .anyMatch(role -> "HR".equalsIgnoreCase(role.getName())); 
            
            if (isHRUser) {
                continue; 
            }

            boolean hasLoggedTime = timesheetService.hasUserLoggedTimeForDate(username, today);
            
            // जर युझरने आज दिवसभरात कोणतीही एन्ट्री केली नसेल (हजर नसेल)
            if (!hasLoggedTime) {
                Timesheet absentRecord = new Timesheet();
                absentRecord.setDate(today);
                
                // जर आज रविवार असेल तर "Sunday" स्टेटस द्या, नाहीतर "Absent" द्या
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
