package com.org.Excel;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.*;

import com.org.Entity.Timesheet;

import org.apache.poi.ss.util.CellRangeAddress;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class TimesheetExcelExporter {
    private XSSFWorkbook workbook;
    private XSSFSheet sheet;
    private List<Timesheet> listTimesheets;
    private String companyName;
    private String loggedInUserName;
    private String selectedMonth;
   

    public TimesheetExcelExporter(List<Timesheet> listTimesheets,String companyName, String loggedInUserName, String month) {
        this.listTimesheets = listTimesheets;
        this.companyName= companyName;
        this.loggedInUserName = loggedInUserName;        
        this.selectedMonth = month;
        
        workbook = new XSSFWorkbook();
    }

    public void export(HttpServletResponse response) throws IOException {
        sheet = workbook.createSheet("Attendance Report");

        CellStyle titleStyle = createStyle(true, 14, true);
        CellStyle headerStyle = createStyle(true, 11, true);
        CellStyle bodyStyle = createStyle(false, 11, true);
        
        Row titleRow = sheet.createRow(0);
        createCell(titleRow, 0, companyName , titleStyle);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 6));

        Row nameRow = sheet.createRow(1);
        createCell(nameRow, 0, "NAME : " + loggedInUserName, headerStyle);
        sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 5));
        
        YearMonth yearMonth = YearMonth.parse(selectedMonth); 
        String formattedMonthYear = yearMonth
                .format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
                .toUpperCase();

        	Row reportTitle = sheet.createRow(2);
        	createCell(reportTitle, 0, "ATTENDANCE FOR " + formattedMonthYear, headerStyle);

        	sheet.addMergedRegion(new CellRangeAddress(2, 2, 0, 5));
  
        Row tableHeader = sheet.createRow(4);
        String[] columns = {"DAYS", "DATE", "IN TIME", "OUT TIME", "DURATION", "REMARK","NIGHT STATUS" };
        for (int i = 0; i < columns.length; i++) {
            createCell(tableHeader, i, columns[i], headerStyle);
            sheet.setColumnWidth(i, 4000);
        }
        if (listTimesheets != null) {
            listTimesheets.sort(Comparator.comparing(Timesheet::getDate, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        int rowCount = 5;
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

        for (Timesheet ts : listTimesheets) {
            Row row = sheet.createRow(rowCount++);
            
            String dayName = getDayFromDate(ts.getDate());
            createCell(row, 0, dayName, bodyStyle);
           
            String dateDisplay = (ts.getDate() != null) ? ts.getDate().format(dateFmt) : "";
            createCell(row, 1, dateDisplay, bodyStyle);

            String in = (ts.getTimeIn() != null) ? ts.getTimeIn().format(timeFmt) : "";
            String out = (ts.getTimeOut() != null) ? ts.getTimeOut().format(timeFmt) : "";
            createCell(row, 2, in, bodyStyle);
            createCell(row, 3, out, bodyStyle);

            long mins = calculateMinutes(ts.getTimeIn(), ts.getTimeOut());
            String dur;

            if (mins < 60) {
                dur = mins + " min";
            } else {
                long hrs = mins / 60;
                long remainingMins = mins % 60;
                
                if (remainingMins == 0) {
                    dur = hrs + " hr";
                } else {
                    dur = hrs + " hr " + remainingMins + " min";
                }
            }
            
            createCell(row, 4, dur, bodyStyle);
            String status = ts.getStatus() != null ? ts.getStatus() : "";
            String leaveType = ts.getLeaveType() != null ? " (" + ts.getLeaveType() + ")" : "";
            createCell(row, 5, status + leaveType, bodyStyle);
            createCell(row,6 , ts.getNightStatus(), bodyStyle);
        }

        int totalAbsent = 0, totalAttended = 0, totalHalfDay = 0, totalPaidLeave = 0, totalFullNight = 0;
        int totalHalfNight = 0, totalSunday = 0, totalHoliday = 0;

        LocalDate today = LocalDate.now();
        YearMonth reportMonth = YearMonth.parse(selectedMonth);

        int daysInMonth = reportMonth.lengthOfMonth();
        int sundayCount = 0;

        if (reportMonth.equals(YearMonth.now())) {
            int lastDay = today.getDayOfMonth();
            for (int day = 1; day <= lastDay; day++) {
                if (reportMonth.atDay(day).getDayOfWeek() == DayOfWeek.SUNDAY) {
                    sundayCount++;
                }
            }
        } else {
            for (int day = 1; day <= reportMonth.lengthOfMonth(); day++) {
                if (reportMonth.atDay(day).getDayOfWeek() == DayOfWeek.SUNDAY) {
                    sundayCount++;
                }
            }
        }
        CellStyle absentStyle = createStyle(false, 11, true, new byte[]{(byte)255, (byte)0, (byte)0});       
        CellStyle sundayStyle = createStyle(false, 11, true, new byte[]{(byte)255, (byte)255, (byte)0});   
        CellStyle holidayStyle = createStyle(false, 11, true, new byte[]{(byte)100, (byte)200, (byte)100});  
        CellStyle baseBodyStyle = createStyle(false, 11, true, null);                                       

        for (int r = 1; r <= rowCount; r++) {
            Row dataRow = sheet.getRow(r);
            if (dataRow == null) continue;
            
            String status = "";
            Cell statusCell = dataRow.getCell(5); 
            if (statusCell != null) {
                status = statusCell.getStringCellValue().toUpperCase().trim();
                
                if (status.equals("PRESENT") || status.equals("P")) {
                    totalAttended++;
                } 
                else if (status.startsWith("LEAVE")) {
                    totalPaidLeave++; 
                } 
                else if (status.startsWith("ABSENT") || status.equals("A")) {
                    totalAbsent++;
                } 
                else if (status.equals("HALF DAY")) {
                    totalHalfDay++;
                } 
                else if (status.equals("SUNDAY")) {
                    totalSunday++;
                }                 
                else if (status.equals("HOLIDAY")) {
                    totalHoliday++;
                }
            }
            Cell nightCell = dataRow.getCell(6);
            if (nightCell != null) {
                String nightStatus = nightCell.getStringCellValue().toUpperCase().trim();
                switch (nightStatus) {
                    case "FULL NIGHT": totalFullNight++; break;
                    case "HALF NIGHT": totalHalfNight++; break;
                }
            }
            String upperStatus = status != null ? status.toUpperCase() : "";
           
            CellStyle rowStyle = baseBodyStyle;
            if (upperStatus.startsWith("ABSENT") || upperStatus.equals("A")) {
                rowStyle = absentStyle;
            } else if (status.equals("SUNDAY")) {
                rowStyle = sundayStyle;
            } else if (status.equals("HOLIDAY")) {
                rowStyle = holidayStyle;
            }
            for (int col = 0; col <= 6; col++) {
                Cell cell = dataRow.getCell(col);
                if (cell == null) {
                    cell = dataRow.createCell(col);
                }
                cell.setCellStyle(rowStyle);
            }
        }

        int footerStart = rowCount + 2;
        double totalAttendanceDays = totalAttended + sundayCount + (totalFullNight * 1.0) + (totalHalfNight * 0.5) + (totalHalfDay * 0.5) +  (totalHoliday * 1.0) + + totalPaidLeave; 

        String[] footerLabels = {"TOTAL DAYS", "ABSENT", "ATTENDED", "HALF DAY", "PAID LEAVE", "FULL NIGHT", "HALF NIGHT", "SUNDAY", "HOLIDAY", "TOTAL ATTENDANCE DAYS"};
        Object[] footerValues = {daysInMonth, totalAbsent, totalAttended, totalHalfDay,totalPaidLeave, totalFullNight, totalHalfNight, sundayCount, totalHoliday, totalAttendanceDays};
        
        for (int i = 0; i < footerLabels.length; i++) {
            Row footerRow = sheet.createRow(footerStart + i);
           
            CellStyle currentFooterValueStyle = bodyStyle; 
            String label = footerLabels[i];
            
            if (label.equals("ABSENT")) {
                currentFooterValueStyle = absentStyle;
            } else if (label.equals("SUNDAY")) {
                currentFooterValueStyle = sundayStyle;
            } else if (label.equals("HOLIDAY")) {
                currentFooterValueStyle = holidayStyle;
            }
            createCell(footerRow, 4, footerLabels[i], headerStyle);
            createCell(footerRow, 5, String.valueOf(footerValues[i]), currentFooterValueStyle);
        }
        ServletOutputStream outputStream = response.getOutputStream();
        workbook.write(outputStream);
        workbook.close();
        outputStream.close();
    }
    private String getDayFromDate(LocalDate date) {
        if (date == null) return "";
        try {
            return date.getDayOfWeek().name().substring(0, 3).toUpperCase();
        } catch (Exception e) {
            return "";
        }
    }
    private CellStyle createStyle(boolean bold, int size, boolean border) {
        return createStyle(bold, size, border, null);
    }

    private CellStyle createStyle(boolean bold, int size, boolean border, byte[] rgbColor) {
        CellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(bold);
        font.setFontHeightInPoints((short) size);
        style.setFont(font);
        
        if (border) {
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            style.setBorderTop(BorderStyle.THIN);
        }

        if (rgbColor != null) {
            XSSFColor customColor = new XSSFColor(rgbColor, null);
            ((XSSFCellStyle) style).setFillForegroundColor(customColor);
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }

        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    private void createCell(Row row, int columnCount, Object value, CellStyle style) {
        Cell cell = row.createCell(columnCount);
        cell.setCellValue(value != null ? value.toString() : "");
        cell.setCellStyle(style);
    }

    private long calculateMinutes(LocalTime start, LocalTime end) {
        if (start == null || end == null) return 0;
        long diff = Duration.between(start, end).toMinutes();
        return (diff < 0) ? diff + 1440 : diff;
    }
}
