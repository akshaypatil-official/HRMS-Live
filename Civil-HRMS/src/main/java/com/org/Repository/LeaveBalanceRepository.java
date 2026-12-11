package com.org.Repository;

import java.time.LocalDate;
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

	 @Query("SELECT lb FROM LeaveBalance lb WHERE lb.employee = :employee AND lb.leaveType = :leaveType ORDER BY lb.expiryDate ASC")
	    List<LeaveBalance> findAllByEmployeeAndLeaveTypeOrderByExpiry(
	            @Param("employee") User employee,
	            @Param("leaveType") String leaveType);

	 @Query("SELECT COUNT(lb) > 0 FROM LeaveBalance lb WHERE lb.employee.user_id = :userId AND LOWER(lb.leaveType) = 'comp off' AND lb.creditedDate = :workDate")
	 boolean existsCompOffForDate(@Param("userId") Long userId, @Param("workDate") LocalDate workDate);
	 
}
