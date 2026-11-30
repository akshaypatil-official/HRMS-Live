package com.org.Controller;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


import com.org.Entity.User;
import com.org.Repository.UserRepository;
import com.org.Service.LeaveService;

@Component
public class LeaveScheduler {
		
	 private final UserRepository userRepository;

	 private final LeaveService leaveService;

     LeaveScheduler(UserRepository userRepository, LeaveService leaveService) {
          this.userRepository = userRepository;
          this.leaveService = leaveService;
     } 

//     @Scheduled(cron = "0 0 0 1 * ?")
     public void addMonthlyEarnedLeave() {

         // 1. सर्व युझर्सचे IDs एकाच लिस्टमध्ये गोळा करा
         List<Long> allUserIds = userRepository.findAll().stream()
                 .map(User::getUser_id)
                 .collect(Collectors.toList());

         // 2. तुमची रेडीमेड मेथड थेट कॉल करा आणि पूर्ण लिस्ट एकाच वेळी पास करा
         try {
             leaveService.creditLeaveToEmployees(allUserIds, "Earned", 1.5);
             System.out.println("Monthly 1.5 Earned Leave credited successfully to all employees!");
         } catch (Exception e) {
             System.err.println("Error while running monthly leave scheduler: " + e.getMessage());
         }
     }
}
