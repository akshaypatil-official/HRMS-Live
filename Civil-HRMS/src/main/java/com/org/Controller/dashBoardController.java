package com.org.Controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.org.Entity.Timesheet;
import com.org.Service.dashBoardService;

@Controller
@RequestMapping("/dashBoard")
public class dashBoardController {

    private final dashBoardService dashBoardServ;

    public dashBoardController(dashBoardService dashBoardServ) {
        this.dashBoardServ = dashBoardServ;
    }
    
    @GetMapping
    public String dashBoard(
        @RequestParam(value = "dateSearch", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateSearch,
        Model model) {

        if (dateSearch == null) {
            dateSearch = LocalDate.now();
        }

        // 1. Sirf 3 zaroori DB calls (No duplicate queries)
        List<Timesheet> activities = Optional.ofNullable(dashBoardServ.getAttendanceByDate(dateSearch))
                                             .orElse(Collections.emptyList());
        int totalUsers = dashBoardServ.getTotalUsersCount();
        List<String> missingAttendanceNames = Optional.ofNullable(dashBoardServ.getMissingAttendanceNames(dateSearch))
                                                      .orElse(Collections.emptyList());

        // 2. Pending Count (Missing Attendance Count) bina extra query ke nikalein
        int pendingApprovals = missingAttendanceNames.size();

        // 3. Missing Attendance + Unapproved Timesheets ko merge karein
        List<String> totalPendingActionList = new ArrayList<>(missingAttendanceNames);

        List<String> pendingApprovalNames = activities.stream()
            .filter(activity -> activity.getStatus() == null && activity.getUser() != null)
            .map(activity -> activity.getUser().getFirstName() + " " + activity.getUser().getLastName())
            .collect(Collectors.toList());

        totalPendingActionList.addAll(pendingApprovalNames);

        // 4. Populate Spring UI Model
        model.addAttribute("activities", activities);
        model.addAttribute("totalEmployees", totalUsers);
        model.addAttribute("pendingApprovals", pendingApprovals);
        model.addAttribute("currentSearchDate", dateSearch);
        model.addAttribute("pendingEmployees", totalPendingActionList);

        return "dash-Board";
    }
}