package com.org.Repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.org.Entity.Leave;

public interface LeaveRepository extends JpaRepository<Leave, Long> {
	
	long countByStatusIgnoreCase(String status);

	@Query("SELECT l FROM Leave l WHERE l.user.user_id = :userId")
    List<Leave> findByUserId(@Param("userId") Long userId);

}
