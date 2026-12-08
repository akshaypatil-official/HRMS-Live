package com.org.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.org.Entity.LeaveBalance;
import com.org.Entity.User;


public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long>{

	 @Query("SELECT lb FROM LeaveBalance lb WHERE lb.employee.user_id = :userId AND lb.leaveType = :leaveType")
	    Optional<LeaveBalance> findByEmployee_User_idAndLeaveType(@Param("userId") Long userId, @Param("leaveType") String leaveType);

	 @Query("SELECT lb FROM LeaveBalance lb WHERE lb.employee.user_id = :userId")
	 List<LeaveBalance> findAllByEmployeeId(@Param("userId") Long userId);
	 
	 Optional<LeaveBalance> findByEmployeeAndLeaveType(User employee, String leaveType);
	 
	 List<LeaveBalance> findByLeaveTypeIgnoreCase(String string);
	 
}
