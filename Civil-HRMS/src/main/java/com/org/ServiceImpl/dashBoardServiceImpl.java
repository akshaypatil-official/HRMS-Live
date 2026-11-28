package com.org.ServiceImpl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import com.org.Entity.Timesheet;
import com.org.Entity.User;
import com.org.Repository.UserRepository;
import com.org.Repository.dashBoardRepository;
import com.org.Service.dashBoardService;

@Service
public class dashBoardServiceImpl implements dashBoardService {

    private final dashBoardRepository dashBoardRepo;
    private final UserRepository userRepo;

    dashBoardServiceImpl(UserRepository userRepo, dashBoardRepository dashBoardRepo) {
        this.userRepo = userRepo;
        this.dashBoardRepo = dashBoardRepo;
    }
	
    @Override
    public List<Timesheet> getAttendanceByDate(LocalDate date) {
        return dashBoardRepo.findByDate(date);
    }

    @Override
    public int getTotalUsersCount() {
        return userRepo.getTotalUserCount();
    }
	 
    @Override
    public int getActiveCount(LocalDate date) {
        return dashBoardRepo.countActiveNow(date);
    }

    @Override
    public int getPendingCount(LocalDate date) {
        int totalUsers = userRepo.getTotalUserCount();
        int activeUsers = dashBoardRepo.countActiveNow(date);
        return totalUsers - activeUsers;
    }

    // 🔥 NEW OPTIMIZED METHOD: Bina poora Object load kiye sirf names nikalna
    @Override
    public List<String> getMissingAttendanceNames(LocalDate date) {
        return userRepo.findMissingAttendanceNamesByDate(date);
    }

    @Override
    public List<User> getAllUsers() {
        return userRepo.findAll(); // Agar kahi aur use hota ho toh rehne dein
    }
}
