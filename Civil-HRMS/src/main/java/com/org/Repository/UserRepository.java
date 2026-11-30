package com.org.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.org.Entity.LeaveBalance;
import com.org.Entity.User;


@Repository
public interface UserRepository extends JpaRepository<User, Long>{

	User findByEmail(String email);
	    
	    @Query(value = "SELECT c.name FROM user u " +
                "JOIN companies c ON u.company_id = c.id " +
                "WHERE u.user_id = :user_id", nativeQuery = true)
 String findCompanyNameByUser_Id(@Param("user_id") Long user_Id);

	    
	    @Query(value = "SELECT u.user_id, u.first_name, u.last_name, u.email, " +
	               "t.id, t.date, t.time_in, t.time_out, t.location, t.status, t.photo, t.out_photo " +
	               "FROM user u " +
	               "LEFT JOIN timesheet t ON u.user_id = t.user_id AND t.date >= :startDate " +
	               "WHERE u.first_name LIKE CONCAT(:searchTerm, '%') " +
	               "   OR u.last_name LIKE CONCAT(:searchTerm, '%') " +
	               "   OR CONCAT(u.first_name, ' ', u.last_name) LIKE CONCAT(:searchTerm, '%') " +
	               "ORDER BY t.date DESC " +
	               "LIMIT 100",
	       nativeQuery = true)
	List<Object[]> searchUsersWithTimesheets(
	    @Param("searchTerm") String searchTerm,
	    @Param("startDate") LocalDate startDate
	);

@Query(value = "SELECT COUNT(user_id) FROM attendance_tracker.user", nativeQuery = true)
int getTotalUserCount();


@Query("SELECT CONCAT(u.firstName, ' ', u.lastName) FROM User u WHERE u.user_id NOT IN " +
	       "(SELECT t.user.user_id FROM Timesheet t WHERE t.date = :dateSearch AND t.user IS NOT NULL)")
	List<String> findMissingAttendanceNamesByDate(@Param("dateSearch") LocalDate dateSearch);

Optional<User> findByFirstName(String firstName);


@Query("SELECT u FROM User u WHERE " +
	       "LOWER(CONCAT(u.firstName, ' ', COALESCE(u.lastName, ''))) LIKE LOWER(CONCAT('%', :name, '%'))")
	List<User> findByFirstNameOrLastName(@Param("name") String name);


}
