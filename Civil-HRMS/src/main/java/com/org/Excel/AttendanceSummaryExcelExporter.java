package com.org.Excel;

import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import com.org.Entity.Timesheet;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AttendanceSummaryExcelExporter {
    private XSSFWorkbook workbook;
    private XSSFSheet sheet;
    private List<Timesheet> summaryList;
    private String companyName;
    private String monthStr;
    private int daysInMonth;

    public AttendanceSummaryExcelExporter(List<Timesheet> summaryList, String companyName, String monthStr) {
        this.summaryList = summaryList;
        this.companyName = companyName;
        this.monthStr = monthStr;
        this.workbook = new XSSFWorkbook();
        try {
            YearMonth parsedMonth = YearMonth.parse(monthStr); // Expects "YYYY-MM"
            this.daysInMonth = parsedMonth.lengthOfMonth();
        } catch (Exception e) {
            this.daysInMonth = 30;
        }
    }
  
    private void writeHeaderLine() {
        sheet = workbook.createSheet("Attendance Summary");
        Row titleRow = sheet.createRow(0);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(companyName + " - Attendance Summary (" + monthStr + ")");
        
        CellStyle titleStyle = workbook.createCellStyle();
        XSSFFont titleFont = workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 16);
        titleStyle.setFont(titleFont);
        titleCell.setCellStyle(titleStyle);

        Row headerRow = sheet.createRow(2);
        CellStyle headerStyle = workbook.createCellStyle();
        XSSFFont headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerFont.setFontHeightInPoints((short) 12);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        // सुधारणा: "HALF DAY" कॉलम इथून काढला आहे
        String[] headers = { 
            "EMPLOYEE NAME", "COMPANY NAME", "TOTAL DAYS", "PRESENT DAYS", 
            "ABSENT DAYS", "PAID LEAVE", "FULL NIGHT", "HALF NIGHT", "SUNDAY", "WORKING SUNDAY", "HOLYDAYS", "TOTAL ATTENDANCE DAYS" 
        };

        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    private void writeDataLines() { 
        int rowCount = 3; 
        CellStyle cellStyle = workbook.createCellStyle(); 
        XSSFFont font = workbook.createFont(); 
        font.setFontHeightInPoints((short) 11); 
        cellStyle.setFont(font); 

        LocalDate today = LocalDate.now(); 
        YearMonth reportMonth = YearMonth.parse(monthStr); 
        int currentMonthLength = reportMonth.lengthOfMonth();
        boolean isCurrentMonth = reportMonth.equals(YearMonth.now());

        for (Timesheet record : summaryList) { 
            Row row = sheet.createRow(rowCount++); 
            int columnCount = 0; 

            // 1. EMPLOYEE NAME 
            String fullName = ""; 
            if (record.getUser() != null) { 
                String firstName = record.getUser().getFirstName() != null ? record.getUser().getFirstName() : ""; 
                String lastName = record.getUser().getLastName() != null ? record.getUser().getLastName() : ""; 
                fullName = (firstName + " " + lastName).trim(); 
            } 
            createCell(row, columnCount++, fullName, cellStyle); 

            // 2. COMPANY NAME 
            String compName = (record.getUser() != null && record.getUser().getCompany() != null) ? record.getUser().getCompany().getName() : ""; 
            createCell(row, columnCount++, compName, cellStyle); 

            // 3. TOTAL DAYS 
            createCell(row, columnCount++, this.daysInMonth, cellStyle); 

            // Joining Date Logic 
            int startDay = 1; 
            if (record.getUser() != null && record.getUser().getDoj() != null && !record.getUser().getDoj().trim().isEmpty()) { 
                try { 
                    LocalDate joiningDate = LocalDate.parse(record.getUser().getDoj().trim()); 
                    if (YearMonth.from(joiningDate).equals(reportMonth)) { 
                        startDay = joiningDate.getDayOfMonth(); 
                    } 
                } catch (Exception e) { 
                    startDay = 1; 
                } 
            } 

            int lastDay = isCurrentMonth ? today.getDayOfMonth() : currentMonthLength; 

            int sundayCount = 0; 
            for (int day = startDay; day <= lastDay; day++) { 
                if (reportMonth.atDay(day).getDayOfWeek() == DayOfWeek.SUNDAY) { 
                    sundayCount++; 
                } 
            } 

            String rawStatus = record.getStatus(); 
            String nightStatus = record.getNightStatus(); 

            double presentDays = countStatus(rawStatus, "Present"); 
            double absentDays = countStatus(rawStatus, "Absent"); 
            double halfDays = countStatus(rawStatus, "Half Day"); 
            
            double paidLeaves = countStatus(rawStatus, "Leave"); 
            
            double fullNights = countStatus(nightStatus, "Full Night"); 
            double halfNights = countStatus(nightStatus, "Half Night"); 
            double sundayDays = sundayCount; 
            double workingSunday = countStatus(rawStatus, "WorkingSun"); 
            double holiDays = countStatus(rawStatus, "holiDay"); 

            if (halfDays > 0) {
                presentDays += (halfDays * 0.5); 
                absentDays += (halfDays * 0.5);  
            }
            double totalAttendance = presentDays + paidLeaves + fullNights + (halfNights * 0.5) + sundayDays + holiDays + workingSunday; 
            createCell(row, columnCount++, presentDays, cellStyle);     // 4. PRESENT DAYS 
            createCell(row, columnCount++, absentDays, cellStyle);      // 5. ABSENT DAYS 
            createCell(row, columnCount++, paidLeaves, cellStyle);      // 6. PAID LEAVE <-- नवीन जोडला आहे
            createCell(row, columnCount++, fullNights, cellStyle);      // 7. FULL NIGHT 
            createCell(row, columnCount++, halfNights, cellStyle);      // 8. HALF NIGHT 
            createCell(row, columnCount++, sundayDays, cellStyle);      // 9. SUNDAY 
            createCell(row, columnCount++, workingSunday, cellStyle);   // 10. WORKING SUNDAY 
            createCell(row, columnCount++, holiDays, cellStyle);        // 11. HOLYDAYS 
            createCell(row, columnCount++, totalAttendance, cellStyle); // 12. TOTAL ATTENDANCE DAYS 
        }     
        
        // एकूण १२ कॉलम्ससाठी ऑटो-साइज लूप लिमिट १२ केली
        for (int i = 0; i < 12; i++) {
            sheet.autoSizeColumn(i);
        }
    }

 
    private double countStatus(String rawStatus, String target) {
        if (rawStatus == null || rawStatus.trim().isEmpty()) {
            return 0.0;
        }
        String cleanStatus = rawStatus.trim();

        // 1. Mass summary keywords
        if (cleanStatus.equalsIgnoreCase("All Present") || cleanStatus.equalsIgnoreCase("Present All")) {
            return target.equalsIgnoreCase("Present") ? this.daysInMonth : 0.0;
        }
        if (cleanStatus.equalsIgnoreCase("All Leave") || cleanStatus.equalsIgnoreCase("All Absent") || cleanStatus.equalsIgnoreCase("Absent All")) {
            return target.equalsIgnoreCase("Absent") ? this.daysInMonth : 0.0;
        }

        if (!cleanStatus.toLowerCase().contains(target.toLowerCase())) {
            return 0.0;
        }
        
        // 2. जर "3 Present" किंवा "1.5 Leave" असा आकडा आधी असेल तर तो काढण्यासाठी पॅटर्न
        Pattern pattern = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*" + Pattern.quote(target), Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(cleanStatus);
        if (matcher.find()) {
            try {
                return Double.parseDouble(matcher.group(1));
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }
        double count = 0;
        String targetLower = target.toLowerCase();
        
        if (cleanStatus.contains(",")) {
            String[] days = cleanStatus.split(",");
            for (String dayStatus : days) {
                String dayClean = dayStatus.trim().toLowerCase();
                // येथे बदल केला: अचूक मॅच किंवा शब्दाची सुरुवात target ने झाल्यास (उदा. leave (sick) मध्ये leave ने सुरुवात होते)
                if (dayClean.equalsIgnoreCase(targetLower) || dayClean.startsWith(targetLower)) {
                    count++;
                }
            }
        } else {
            String dayClean = cleanStatus.toLowerCase();
            if (dayClean.equalsIgnoreCase(targetLower) || dayClean.startsWith(targetLower)) {
                count = 1.0;
            }
        }
        return count;
    }

    private void createCell(Row row, int columnCount, Object value, CellStyle style) {
        Cell cell = row.createCell(columnCount);
        // Type checking चा क्रम योग्य आहे
        if (value instanceof Integer) {
            cell.setCellValue((Integer) value);
        } else if (value instanceof Long) {
            cell.setCellValue((Long) value);
        } else if (value instanceof Double) {
            cell.setCellValue((Double) value);
        } else if (value instanceof Boolean) {
            cell.setCellValue((Boolean) value);
        } else {
            cell.setCellValue(value != null ? value.toString() : "");
        }
        cell.setCellStyle(style);
    }

    public void export(HttpServletResponse response) throws IOException {
        writeHeaderLine();
        writeDataLines();
        // बदल ३: मोठा डेटा असल्यास फ्लश (Flush) करणे सुरक्षित असते
        response.flushBuffer(); 
        
        workbook.write(response.getOutputStream());
        workbook.close();
    }
}
