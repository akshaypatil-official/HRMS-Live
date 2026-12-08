package com.org.Entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "leave_balance",
uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "leave_type"})
)
public class LeaveBalance {

	  @Id
	    @GeneratedValue(strategy = GenerationType.IDENTITY)
	    private Long id;

	    @ManyToOne(fetch = FetchType.LAZY)
	    @JoinColumn(name = "user_id", nullable = false)
	    private User employee; 

	    @Column(name = "leave_type", nullable = false)
	    private String leaveType;

	    @Column(name = "opening_balance", nullable = false)
	    private Double openingBalance = 0.0;

	    @Column(name = "leave_credited", nullable = false)
	    private Double leaveCredited = 0.0;

	    @Column(name = "leave_used")
	    private Double leaveUsed = 0.0;

	    @Column(name = "closing_balance")
	    private Double closingBalance = 0.0;

	    @Column(name = "credited_date")
	    private LocalDate creditedDate;
	    
	    private LocalDate expiryDate;
	    
	    
	    @PrePersist
	    @PreUpdate
	    public void calculateClosingBalance() {
	        double open = (this.openingBalance != null) ? this.openingBalance : 0.0;
	        double credited = (this.leaveCredited != null) ? this.leaveCredited : 0.0;
	        double used = (this.leaveUsed != null) ? this.leaveUsed : 0.0;
	        this.closingBalance = (open + credited) - used;
	    }

	    // Default Constructor
	    public LeaveBalance() {
	    }

	    // Getters and Setters
	    public Long getId() {
	        return id;
	    }

	    public void setId(Long id) {
	        this.id = id;
	    }

	    public User getEmployee() {
	        return employee;
	    }

	    public void setEmployee(User employee) {
	        this.employee = employee;
	    }

	    public String getLeaveType() {
	        return leaveType;
	    }

	    public void setLeaveType(String leaveType) {
	        this.leaveType = leaveType;
	    }

	    public Double getOpeningBalance() {
	        return openingBalance;
	    }

	    public void setOpeningBalance(Double openingBalance) {
	        this.openingBalance = openingBalance;
	    }

	    public Double getLeaveCredited() {
	        return leaveCredited;
	    }

	    public void setLeaveCredited(Double leaveCredited) {
	        this.leaveCredited = leaveCredited;
	    }

	    public Double getLeaveUsed() {
	        return leaveUsed;
	    }

	    public void setLeaveUsed(Double leaveUsed) {
	        this.leaveUsed = leaveUsed;
	    }

	    public Double getClosingBalance() {
	        return closingBalance;
	    }

	    public void setClosingBalance(Double closingBalance) {
	        this.closingBalance = closingBalance;
	    }

		public LocalDate getCreditedDate() {
			return creditedDate;
		}

		public void setCreditedDate(LocalDate creditedDate) {
			this.creditedDate = creditedDate;
		}

		public LocalDate getExpiryDate() {
			return expiryDate;
		}

		public void setExpiryDate(LocalDate expiryDate) {
			this.expiryDate = expiryDate;
		}

		
}
