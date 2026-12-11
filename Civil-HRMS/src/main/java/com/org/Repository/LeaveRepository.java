package com.org.Repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.org.Entity.Leave;
import com.org.Entity.User;

public interface LeaveRepository extends JpaRepository<Leave, Long> {
	
	long countByStatusIgnoreCase(String status);

	@Query("SELECT l FROM Leave l WHERE l.user.user_id = :userId")
    List<Leave> findByUserId(@Param("userId") Long userId);

	@Query("SELECT COUNT(l) > 0 FROM Leave l WHERE l.user.user_id = :userId " +
		       "AND l.status <> 'REJECTED' " +
		       "AND l.startDate <= :endDate AND l.endDate >= :startDate")
		boolean existsOverlappingLeave(@Param("userId") Long userId, 
		                               @Param("startDate") LocalDate startDate, 
		                               @Param("endDate") LocalDate endDate);

	List<Leave> findByUserAndStatus(User user, String string);

}
