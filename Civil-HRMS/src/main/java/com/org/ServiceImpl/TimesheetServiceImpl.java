package com.org.ServiceImpl;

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
import com.org.Entity.Timesheet;
import com.org.Entity.User;
import com.org.Repository.TimesheetRepository;
import com.org.Repository.UserRepository;
import com.org.Service.TimesheetService;
import jakarta.transaction.Transactional;


@Service
public class TimesheetServiceImpl implements TimesheetService{

	 private final TimesheetRepository timesheetRepo;

	    private final UserRepository userRepo;

     TimesheetServiceImpl(TimesheetRepository timesheetRepo, UserRepository userRepo) {
          this.timesheetRepo = timesheetRepo;
          this.userRepo = userRepo;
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
         
         // २. बदल: जर युझर HR नसेल (!isHRUser), तरच हा ऑटो-एब्सेंटचा लूप चालू द्या
         if (!isHRUser) {
             LocalDate joiningDate = user.getCreatedAt() != null ? user.getCreatedAt() : today; 
              
             // CALCULATE DYNAMIC LOOP LIMIT 
             long daysSinceJoined = java.time.temporal.ChronoUnit.DAYS.between(joiningDate, today); 
             int maxLookbackDays = (daysSinceJoined <= 2) ? 2 : 10; 
              
             // Batch Processing करून डेटाबेस लोड कमी केला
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
         
         // १. युझर HR आहे की नाही हे फ्लॅगमध्ये चेक करा
         boolean isHRUser = user.getRoles() != null && user.getRoles().stream()
                    .anyMatch(role -> "HR".equalsIgnoreCase(role.getName()));
        
         // २. जर HR युझर स्वतः हजेरी भरायचा प्रयत्न करत असेल, तर त्याला ब्लॉक करा
         if (isHRUser) { 
             throw new RuntimeException("HR रोलसाठी टाईमशीट/अटेंडन्स भरण्याची परवानगी नाही.");
         }
        
         LocalDate today = LocalDate.now(); 
         List<Timesheet> existingRows = timesheetRepo.findByUserAndDate(user, today); 
         
         if (!existingRows.isEmpty()) { 
             Timesheet existingRecord = existingRows.get(0); 
              
             if (timesheet.getTimeOut() != null) { 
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
             // ४. MORNING LOGIC (तुमचे मूळ लॉजिक सुरक्षित आहे):
             timesheet.setUser(user); 
             timesheet.setDate(today); 
              
             if ("DayNight".equals(timesheet.getStatus())) { 
                 timesheet.setTimeIn(null); 
                 timesheet.setTimeOut(null); 
             } else { 
                 if (timesheet.getStatus() == null) { 
                     timesheet.setStatus("Present"); 
                 } 
                 timesheet.setNightStatus(null); 
                 timesheet.setNightTimeIn(null); 
                 timesheet.setNightTimeOut(null); 
             } 
             timesheetRepo.save(timesheet); 
         } 
     }


		@Override
		public List<Timesheet> findAll() {
			// TODO Auto-generated method stub
			 return timesheetRepo.findAll();
		}

		@Override
		public boolean hasUserLoggedTimeForDate(String email, LocalDate today) {
		    // 1. Find the user by email first
		    User user = userRepo.findByEmail(email);
		    
		    // 2. If the user doesn't exist, they haven't logged time
		    if (user == null) {
		        return false;
		    }
		    
		    // 3. Query the repository using the User object and the date
		    return timesheetRepo.existsByUserAndDate(user, today);
		}

		@Override
	    public List<Timesheet> findByUserAndMonth(String userId, int year, int month) {
	        // Logs the parameters to the console for easy debugging
	        System.out.println("Service Layer -> Fetching data for User: " + userId + ", Year: " + year + ", Month: " + month);
	        
	        // Sends the parameters straight to the database query
	        return timesheetRepo.findByUserAndMonth(userId, year, month);
	    }

		@Override
		@Transactional // Ensures the update operation runs safely inside a database transaction
		public void updateTimesheet(Timesheet timesheet) {
		    // 1. Verify that the timesheet exists in the database first
		    Timesheet existingTimesheet = timesheetRepo.findById(timesheet.getId())
		            .orElseThrow(() -> new IllegalArgumentException("Timesheet not found with ID: " + timesheet.getId()));
		    
		    // 2. Map the updated values from the form to the database entity
		    // Replace these field names with the exact field names in your Timesheet class
		    existingTimesheet.setDate(timesheet.getDate());
		    existingTimesheet.setLocation(timesheet.getLocation());
		    existingTimesheet.setStatus(timesheet.getStatus());
		    existingTimesheet.setTimeIn(timesheet.getTimeIn());
		    existingTimesheet.setTimeOut(timesheet.getTimeOut());
		    existingTimesheet.setNightTimeIn(timesheet.getNightTimeIn());
		    existingTimesheet.setNightTimeOut(timesheet.getNightTimeOut());
		    existingTimesheet.setNightStatus(timesheet.getNightStatus());
		    
		    // If your Timesheet has a relationship with a User, retain it so it doesn't become null
		    if (timesheet.getUser() != null) {
		        existingTimesheet.setUser(timesheet.getUser());
		    }

		    // 3. Save the modified entity back to the database
		    timesheetRepo.save(existingTimesheet);
		}

		@Override
		public Timesheet getTimesheetById(Long id) {
		    // Finds the timesheet by ID, or returns null if it does not exist
		    return timesheetRepo.findById(id).orElse(null);
		}

		@Override
	    public List<Object[]> searchEmployeesByName(String keyword) {
	        // If search input is null or completely blank, return an empty list or fetch all records
	        if (keyword == null || keyword.trim().isEmpty()) {
	            return new ArrayList<>(); 
	        }

	        // Clean up the search string: convert multiple spaces into a single space
	        String cleanedSearchTerm = keyword.trim().replaceAll("\\s+", " ");

	        LocalDate fiftyDaysAgo = LocalDate.now().minusDays(50);
	        // Execute the native SQL search via the repository
	        return userRepo.searchUsersWithTimesheets(cleanedSearchTerm, fiftyDaysAgo);
	    }

	    
	    @Override
	    public List<Timesheet> getAllEmployeesTimesheet(YearMonth month) {
	        LocalDate startDate = month.atDay(1);
	        LocalDate endDate = month.atEndOfMonth();
	        
	        // 1. Fetch all raw records 
	        // (खात्री करा की तुमच्या Repository मध्ये 'JOIN FETCH' वाली क्वेरी वापरली आहे)
	        List<Timesheet> rawTimesheets = timesheetRepo.findByMonthRange(startDate, endDate);
	        
	        if (rawTimesheets == null || rawTimesheets.isEmpty()) {
	            return new ArrayList<>();
	        }

	        // 2. Group records by User Email (Efficent single-pass grouping)
	        Map<String, List<Timesheet>> groupedByUser = rawTimesheets.stream()
	            .filter(t -> t.getUser() != null && t.getUser().getEmail() != null)
	            .collect(Collectors.groupingBy(t -> t.getUser().getEmail()));
	            
	        List<Timesheet> consolidatedList = new ArrayList<>(groupedByUser.size());
	        
	        // 3. Single-loop merge logic (स्पीड वाढवण्यासाठी StringBuilder चा वापर)
	        for (List<Timesheet> userRecords : groupedByUser.values()) {
	            if (userRecords.isEmpty()) continue;
	            
	            Timesheet summaryRecord = new Timesheet();
	            summaryRecord.setUser(userRecords.get(0).getUser());
	            
	            StringBuilder statuses = new StringBuilder();
	            StringBuilder nightStatuses = new StringBuilder();
	            
	            // एकच साधा लूप संपूर्ण महिन्याचा डेटा एकत्र करण्यासाठी (खूप फास्ट चालतो)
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
