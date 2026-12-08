package com.org.ServiceImpl;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.org.Entity.LeaveBalance;
import com.org.Entity.Timesheet;
import com.org.Entity.User;
import com.org.Repository.LeaveBalanceRepository;
import com.org.Repository.TimesheetRepository;
import com.org.Repository.UserRepository;
import com.org.Service.TimesheetService;
import jakarta.transaction.Transactional;


@Service
public class TimesheetServiceImpl implements TimesheetService{

	 private final TimesheetRepository timesheetRepo;
	 private final LeaveBalanceRepository leaveBalanceRepo;
	    private final UserRepository userRepo;

     TimesheetServiceImpl(TimesheetRepository timesheetRepo, UserRepository userRepo, LeaveBalanceRepository leaveBalanceRepo) {
          this.timesheetRepo = timesheetRepo;
          this.userRepo = userRepo;
          this.leaveBalanceRepo = leaveBalanceRepo;
     }
     

     @Override 
     public Page<Timesheet> getTimesheetsByUser(String email, Pageable pageable) { 
         User user = userRepo.findByEmail(email); 
         if (user == null) { 
             return Page.empty(pageable); 
         } 
       
         boolean isHRUser = user.getRoles() != null && user.getRoles().stream()
                    .anyMatch(role -> "HR".equalsIgnoreCase(role.getName()));
         
         LocalDate today = LocalDate.now(); 
         
         if (!isHRUser) {
             LocalDate joiningDate = user.getCreatedAt() != null ? user.getCreatedAt() : today; 
            
             long daysSinceJoined = java.time.temporal.ChronoUnit.DAYS.between(joiningDate, today); 
             int maxLookbackDays = (daysSinceJoined <= 2) ? 2 : 10; 
            
             List<Timesheet> newAbsentRecords = new ArrayList<>();
             for (int i = 1; i <= maxLookbackDays; i++) { 
                 LocalDate checkDate = today.minusDays(i); 
                  
                 if (!timesheetRepo.existsByUserAndDate(user, checkDate)) { 
                     Timesheet absentRecord = new Timesheet(); 
                     absentRecord.setUser(user); 
                     absentRecord.setDate(checkDate); 
                      
                     if (checkDate.getDayOfWeek() == java.time.DayOfWeek.SUNDAY) { 
                         absentRecord.setStatus("Sunday"); 
                     } else { 
                         absentRecord.setStatus("Absent"); 
                     } 
                      
                     absentRecord.setTimeIn(LocalTime.MIDNIGHT); 
                     absentRecord.setTimeOut(LocalTime.MIDNIGHT); 
                     newAbsentRecords.add(absentRecord); 
                 } 
             } 
             if (!newAbsentRecords.isEmpty()) {
                 timesheetRepo.saveAll(newAbsentRecords); 
             }
         } 
        
         LocalDate startDate = today.minusDays(39); 
         Pageable sortedByDate = PageRequest.of( 
             pageable.getPageNumber(), 
             pageable.getPageSize(), 
             Sort.by("date").descending() 
         ); 
          
         return timesheetRepo.findByUserAndDateBetween(user, startDate, today, sortedByDate); 
     }
     
     
     @Override
     @Transactional
     public void saveTimesheet(Timesheet timesheet, String email) {
         User user = userRepo.findByEmail(email);
         if (user == null) {
             throw new RuntimeException("User not found: " + email);
         }
         boolean isHRUser = user.getRoles() != null && user.getRoles().stream()
                 .anyMatch(role -> "HR".equalsIgnoreCase(role.getName()));

         if (isHRUser) {
             throw new RuntimeException("HR रोलसाठी टाईमशीट/अटेंडन्स भरण्याची परवानगी नाही.");
         }

         LocalDate today = LocalDate.now();
         boolean isSunday = (today.getDayOfWeek() == DayOfWeek.SUNDAY); 
         List<Timesheet> existingRows = timesheetRepo.findByUserAndDate(user, today);

         if (!existingRows.isEmpty()) {
             Timesheet existingRecord = existingRows.get(0);

             if (timesheet.getTimeOut() != null) {
                 boolean isFirstCheckout = (existingRecord.getTimeOut() == null);

                 existingRecord.setTimeOut(timesheet.getTimeOut());
                 existingRecord.setOutPhoto(timesheet.getOutPhoto());

                 LocalTime checkout = timesheet.getTimeOut();
                 LocalTime deadline3PM = LocalTime.of(15, 0);
                 LocalTime nightStart = LocalTime.of(23, 0);
                 LocalTime nightEnd = LocalTime.of(1, 0);

                 boolean isHalfNight = !checkout.isBefore(nightStart) || !checkout.isAfter(nightEnd);
                 boolean isFullNight = checkout.isAfter(nightEnd) && checkout.isBefore(LocalTime.of(6, 0));

                 if (isHalfNight) {
                     existingRecord.setNightStatus("half night");
                 } else if (isFullNight) {
                     existingRecord.setNightStatus("full night");
                 } else if (checkout.isBefore(deadline3PM)) {
                     existingRecord.setStatus("Half Day");
                 }
                 if (isSunday && isFirstCheckout) {
                     
                     double compOffToAdd = checkout.isBefore(deadline3PM) ? 0.5 : 1.0;
                     addCompOffToUser(user, compOffToAdd);
                 }
             }

             if (timesheet.getNightTimeOut() != null) {
                 existingRecord.setNightTimeOut(timesheet.getNightTimeOut());
             }
             if (timesheet.getNightTimeIn() != null && existingRecord.getNightTimeIn() == null) {
                 existingRecord.setNightTimeIn(timesheet.getNightTimeIn());
             }
             if (timesheet.getNightStatus() != null) {
                 existingRecord.setNightStatus(timesheet.getNightStatus());
             }
             if (timesheet.getStatus() != null) {
                 existingRecord.setStatus(timesheet.getStatus());
             }

             timesheetRepo.save(existingRecord);

         } else {
             timesheet.setUser(user);
             timesheet.setDate(today);

             if ("DayNight".equals(timesheet.getStatus())) {
                 timesheet.setTimeIn(null);
                 timesheet.setTimeOut(null);
             } else {
                 if (timesheet.getStatus() == null) {
                     timesheet.setStatus(isSunday ? "WeekOff Working" : "Present");
                 }
                 timesheet.setNightStatus(null);
                 timesheet.setNightTimeIn(null);
                 timesheet.setNightTimeOut(null);
             }
             timesheetRepo.save(timesheet);
         }
     }
     private void addCompOffToUser(User user, double days) {
 	    LocalDate today = LocalDate.now();
 	    LocalDate expiryDate = today.plusMonths(1); 

 	    LeaveBalance compOffRecord = leaveBalanceRepo.findByEmployeeAndLeaveType(user, "Comp Off")
 	            .orElse(null);

 	    if (compOffRecord == null) {
 	        compOffRecord = new LeaveBalance();
 	        compOffRecord.setEmployee(user); 
 	        compOffRecord.setLeaveType("Comp Off");
 	        compOffRecord.setOpeningBalance(0.0);
 	        compOffRecord.setLeaveCredited(days);
 	        compOffRecord.setLeaveUsed(0.0);
 	        compOffRecord.setClosingBalance(days);
 	        compOffRecord.setCreditedDate(today);
 	        compOffRecord.setExpiryDate(expiryDate);
 	    } else {
 	        boolean isExpired = compOffRecord.getExpiryDate() != null 
 	                            && compOffRecord.getExpiryDate().isBefore(today);

 	        if (isExpired) {
 	            compOffRecord.setOpeningBalance(0.0);
 	            compOffRecord.setLeaveCredited(days);
 	            compOffRecord.setLeaveUsed(0.0);
 	            compOffRecord.setClosingBalance(days);
 	        } else {
 	            double currentCredited = compOffRecord.getLeaveCredited() != null ? compOffRecord.getLeaveCredited() : 0.0;
 	            double currentClosing = compOffRecord.getClosingBalance() != null ? compOffRecord.getClosingBalance() : 0.0;

 	            compOffRecord.setLeaveCredited(currentCredited + days);
 	            compOffRecord.setClosingBalance(currentClosing + days);
 	        }
 	        compOffRecord.setCreditedDate(today);
 	        compOffRecord.setExpiryDate(expiryDate);
 	    }

 	    leaveBalanceRepo.save(compOffRecord);
 	}


		@Override
		public List<Timesheet> findAll() {
			
			 return timesheetRepo.findAll();
		}

		@Override
		public boolean hasUserLoggedTimeForDate(String email, LocalDate today) {
		  
		    User user = userRepo.findByEmail(email);
		    if (user == null) {
		        return false;
		    }
		    
		    return timesheetRepo.existsByUserAndDate(user, today);
		}

		@Override
	    public List<Timesheet> findByUserAndMonth(String userId, int year, int month) {
	        System.out.println("Service Layer -> Fetching data for User: " + userId + ", Year: " + year + ", Month: " + month);
	      
	        return timesheetRepo.findByUserAndMonth(userId, year, month);
	    }

		@Override
		@Transactional 
		public void updateTimesheet(Timesheet timesheet) {
		    Timesheet existingTimesheet = timesheetRepo.findById(timesheet.getId())
		            .orElseThrow(() -> new IllegalArgumentException("Timesheet not found with ID: " + timesheet.getId()));
		  
		    existingTimesheet.setDate(timesheet.getDate());
		    existingTimesheet.setLocation(timesheet.getLocation());
		    existingTimesheet.setStatus(timesheet.getStatus());
		    existingTimesheet.setTimeIn(timesheet.getTimeIn());
		    existingTimesheet.setTimeOut(timesheet.getTimeOut());
		    existingTimesheet.setNightTimeIn(timesheet.getNightTimeIn());
		    existingTimesheet.setNightTimeOut(timesheet.getNightTimeOut());
		    existingTimesheet.setNightStatus(timesheet.getNightStatus());
		
		    if (timesheet.getUser() != null) {
		        existingTimesheet.setUser(timesheet.getUser());
		    }

		    timesheetRepo.save(existingTimesheet);
		}

		@Override
		public Timesheet getTimesheetById(Long id) {
		   
		    return timesheetRepo.findById(id).orElse(null);
		}

		@Override
	    public List<Object[]> searchEmployeesByName(String keyword) {
	        
	        if (keyword == null || keyword.trim().isEmpty()) {
	            return new ArrayList<>(); 
	        }

	        String cleanedSearchTerm = keyword.trim().replaceAll("\\s+", " ");

	        LocalDate fiftyDaysAgo = LocalDate.now().minusDays(50);
	        return userRepo.searchUsersWithTimesheets(cleanedSearchTerm, fiftyDaysAgo);
	    }

	    
	    @Override
	    public List<Timesheet> getAllEmployeesTimesheet(YearMonth month) {
	        LocalDate startDate = month.atDay(1);
	        LocalDate endDate = month.atEndOfMonth();
	        
	        List<Timesheet> rawTimesheets = timesheetRepo.findByMonthRange(startDate, endDate);
	        
	        if (rawTimesheets == null || rawTimesheets.isEmpty()) {
	            return new ArrayList<>();
	        }

	        Map<String, List<Timesheet>> groupedByUser = rawTimesheets.stream()
	            .filter(t -> t.getUser() != null && t.getUser().getEmail() != null)
	            .collect(Collectors.groupingBy(t -> t.getUser().getEmail()));
	            
	        List<Timesheet> consolidatedList = new ArrayList<>(groupedByUser.size());
	        
	        for (List<Timesheet> userRecords : groupedByUser.values()) {
	            if (userRecords.isEmpty()) continue;
	            
	            Timesheet summaryRecord = new Timesheet();
	            summaryRecord.setUser(userRecords.get(0).getUser());
	            
	            StringBuilder statuses = new StringBuilder();
	            StringBuilder nightStatuses = new StringBuilder();

	            for (Timesheet record : userRecords) {
	                if (record.getStatus() != null) {
	                    if (statuses.length() > 0) statuses.append(", ");
	                    statuses.append(record.getStatus());
	                }
	                if (record.getNightStatus() != null) {
	                    if (nightStatuses.length() > 0) nightStatuses.append(", ");
	                    nightStatuses.append(record.getNightStatus());
	                }
	            }
	            
	            summaryRecord.setStatus(statuses.toString());
	            summaryRecord.setNightStatus(nightStatuses.toString());
	            
	            consolidatedList.add(summaryRecord);
	        }
	        
	        return consolidatedList;
	    }
}
