package com.org.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.org.Entity.Timesheet;
import com.org.Entity.User;


@Repository
public interface TimesheetRepository extends JpaRepository<Timesheet, Long> {


	List<Timesheet> findByUser_emailAndDateBetween(String email, LocalDate start, LocalDate end);


	 Optional<Timesheet> findByUserAndDateAndTimeOutIsNull(User user, LocalDate date);
	 
	 List<Timesheet> findByUserAndDate(User user, LocalDate date);

	 Page<Timesheet> findByUserAndDateBetween(User user,LocalDate startDate,LocalDate endDate,Pageable pageable);
	 
	
	    Timesheet findTopByUserOrderByDateDesc(User user);
	    
	    
	    boolean existsByUserAndDate(User user, LocalDate date);
	    
	    @Query(value = "SELECT t.* FROM timesheet t " +
                "JOIN user u ON t.user_id = u.user_id " +
                "WHERE u.email = :userId " +
                "AND YEAR(t.date) = :year " +
                "AND MONTH(t.date) = :month", 
        nativeQuery = true)
 List<Timesheet> findByUserAndMonth(
     @Param("userId") String userId, 
     @Param("year") int year, 
     @Param("month") int month
 );


	    @Query("SELECT t FROM Timesheet t " +
	    	       "JOIN FETCH t.user u " +
	    	       "LEFT JOIN FETCH u.company c " +
	    	       "WHERE t.date >= :startDate AND t.date <= :endDate")
	    	List<Timesheet> findByMonthRange(
	    	    @Param("startDate") LocalDate startDate, 
	    	    @Param("endDate") LocalDate endDate
	    	);


	    @Query(value = "SELECT * FROM timesheet WHERE user_id = :userId ORDER BY date DESC, id DESC LIMIT 1", nativeQuery = true)
	    Optional<Timesheet> findLatestTimesheetByUserId(@Param("userId") Long userId);

	    
}
