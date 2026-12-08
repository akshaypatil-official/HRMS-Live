package com.org.Controller;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.org.Entity.LeaveBalance;
import com.org.Entity.User;
import com.org.Repository.LeaveBalanceRepository;
import com.org.Repository.UserRepository;
import com.org.Service.LeaveService;

import jakarta.transaction.Transactional;

@Component
public class LeaveScheduler {
		
	 private final UserRepository userRepository;
	 private final LeaveBalanceRepository leaveBalanceRepository;
	 private final LeaveService leaveService;

	 private static final double MAX_CARRY_FORWARD_LIMIT = 18.0;
	 
     LeaveScheduler(UserRepository userRepository, LeaveService leaveService, LeaveBalanceRepository leaveBalanceRepository) {
          this.userRepository = userRepository;
          this.leaveBalanceRepository = leaveBalanceRepository;
          this.leaveService = leaveService;
     } 

//     @Scheduled(cron = "0 0 0 1 * ?")
     public void addMonthlyEarnedLeave() {

         List<Long> allUserIds = userRepository.findAll().stream()
                 .map(User::getUser_id)
                 .collect(Collectors.toList());

         try {
             leaveService.creditLeaveToEmployees(allUserIds, "Earned", 1.5);
             System.out.println("Monthly 1.5 Earned Leave credited successfully to all employees!");
         } catch (Exception e) {
             System.err.println("Error while running monthly leave scheduler: " + e.getMessage());
         }
     }

     
     @Scheduled(cron = "0 1 0 1 4 ?", zone = "Asia/Kolkata")
     @Transactional
     public void financialYearLeaveRollover() {
         try {
             LocalDate today = LocalDate.now();

             List<LeaveBalance> earnedBalances = leaveBalanceRepository.findByLeaveTypeIgnoreCase("Earned");
             for (LeaveBalance balance : earnedBalances) {
                 double currentClosing = balance.getClosingBalance() != null ? balance.getClosingBalance() : 0.0;
                 double carryForwardAmount = currentClosing > 0 ? Math.min(currentClosing, MAX_CARRY_FORWARD_LIMIT) : 0.0;

                 balance.setOpeningBalance(carryForwardAmount);
                 balance.setLeaveCredited(0.0);
                 balance.setLeaveUsed(0.0);
                 balance.setClosingBalance(carryForwardAmount);
                 balance.setCreditedDate(today);
             }
             leaveBalanceRepository.saveAll(earnedBalances);

             List<LeaveBalance> sickBalances = leaveBalanceRepository.findByLeaveTypeIgnoreCase("Sick");
             for (LeaveBalance balance : sickBalances) {
                 balance.setOpeningBalance(0.0);
                 balance.setLeaveCredited(0.0);
                 balance.setLeaveUsed(0.0);
                 balance.setClosingBalance(0.0);
                 balance.setCreditedDate(today);
             }
             leaveBalanceRepository.saveAll(sickBalances);

             System.out.println("1st April Leave Rollover (Earned Carry Forward & Sick Reset) completed successfully!");
         } catch (Exception e) {
             System.err.println("Error while running 1st April leave rollover scheduler: " + e.getMessage());
         }
     }
}
