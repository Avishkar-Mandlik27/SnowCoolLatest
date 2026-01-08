package com.snowCool.ExcelGenerator;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.snowCool.dto.ChallanDTO;
import com.snowCool.dto.ChallanItemDTO;
import com.snowCool.exception.CustomException;
import com.snowCool.model.ApplicationSettings;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.ChallanType;
import com.snowCool.model.Customer;
import com.snowCool.model.Profile;
import com.snowCool.repositories.ApplicationSettingsRepository;
import com.snowCool.repositories.ChallanRepository;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.repositories.ProfileRepository;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ChallanExcel {

    @Autowired
    private ChallanRepository challanRepo;

    @Autowired
    private ApplicationSettingsRepository appRepo;

    @Autowired
    private ProfileRepository profileRepo;
    
    @Autowired CustomerRepository customerRepository;

    public byte[] generateExcelForSingleChallan(int challanId) throws Exception {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        Challan challan = challanRepo.findByIdWithItems(challanId)
                .orElseThrow(() -> new CustomException("Challan not found: " + challanId, HttpStatus.NOT_FOUND));

        Customer customer = challan.getCustomer();
        if (customer == null) throw new CustomException("Customer not found", HttpStatus.NOT_FOUND);

        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);

        Workbook workbook = new XSSFWorkbook();

        // Sanitize sheet name to remove invalid characters (especially /)
        String safeSheetName = sanitizeSheetName("Challan " + challan.getChallanNumber());
        Sheet sheet = workbook.createSheet(safeSheetName);

        // === STYLES ===
        CellStyle boldStyle = workbook.createCellStyle();
        Font boldFont = workbook.createFont();
        boldFont.setBold(true);
        boldStyle.setFont(boldFont);

        CellStyle centerStyle = workbook.createCellStyle();
        centerStyle.setAlignment(HorizontalAlignment.CENTER);
        centerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

        CellStyle headerStyle = workbook.createCellStyle();
        headerStyle.cloneStyleFrom(boldStyle);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

        CellStyle borderStyle = workbook.createCellStyle();
        borderStyle.setBorderTop(BorderStyle.THIN);
        borderStyle.setBorderBottom(BorderStyle.THIN);
        borderStyle.setBorderLeft(BorderStyle.THIN);
        borderStyle.setBorderRight(BorderStyle.THIN);

        int rowNum = 0;

        // === HEADER – 3 COLUMNS ===
        // Row 0: SNOWCOOL (left merged 0-1), Company Name (middle merged 2-3), ORIGINAL FOR RECIPIENT (right merged 4-5)
        Row headerRow0 = sheet.createRow(rowNum++);
        Cell logoCell = headerRow0.createCell(0);
        logoCell.setCellValue("SNOWCOOL TRADING CO."); // Placeholder for logo
        logoCell.setCellStyle(centerStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 1));

        Cell companyCell = headerRow0.createCell(2);
        companyCell.setCellValue("SNOWCOOL TRADING CO.");
        companyCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 2, 3));

        Cell originalCell = headerRow0.createCell(4);
        originalCell.setCellValue("ORIGINAL FOR RECIPIENT");
        originalCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 4, 5));

        // Row 1: Blank left, Address middle, DELIVERY CHALLAN right
        Row headerRow1 = sheet.createRow(rowNum++);
        Cell addressCell = headerRow1.createCell(2);
        addressCell.setCellValue(safe(profile != null ? profile.getAddress() : "Parvati"));
        addressCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 2, 3));

        Cell deliveryChallanCell = headerRow1.createCell(4);
        deliveryChallanCell.setCellValue("DELIVERY CHALLAN");
        deliveryChallanCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 4, 5));

        // Row 2: Blank left, Ph No middle, DELIVERED right
        Row headerRow2 = sheet.createRow(rowNum++);
        Cell phoneCell = headerRow2.createCell(2);
        phoneCell.setCellValue("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "9876543212"));
        phoneCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 2, 3));

        Cell deliveredCell = headerRow2.createCell(4);
        deliveredCell.setCellValue(challan.getChallanType() != null ? challan.getChallanType().name() : "DELIVERED");
        deliveredCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 4, 5));

        // Row 3: Blank left, E-mail middle, Blank right
        Row headerRow3 = sheet.createRow(rowNum++);
        Cell emailCell = headerRow3.createCell(2);
        emailCell.setCellValue("e-mail: " + safe(profile != null ? profile.getEmailId() : "snowcool8@gmail.com"));
        emailCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 2, 3));

        rowNum++; // spacing

        // === TRANSPORT + CHALLAN INFO ===
        // Transport Detail left merged 0-2, Challan No right merged 3-5
        Row transportDetailRow = sheet.createRow(rowNum++);
        Cell transportDetailCell = transportDetailRow.createCell(0);
        transportDetailCell.setCellValue("Transport Detail :");
        transportDetailCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        Cell challanNoCell = transportDetailRow.createCell(3);
        challanNoCell.setCellValue("Challan No : " + safe(challan.getChallanNumber()) + " Date : " + formatDate(challan.getDate()));
        challanNoCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        // Transport lines left merged 0-2
        Row transport1 = sheet.createRow(rowNum++);
        transport1.createCell(0).setCellValue("Transport : -");
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        Row transport2 = sheet.createRow(rowNum++);
        transport2.createCell(0).setCellValue("Driver Name : - - -");
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        Row transport3 = sheet.createRow(rowNum++);
        transport3.createCell(0).setCellValue("Vehicle No : -");
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        Row challanTypeRow = sheet.createRow(rowNum++);
        challanTypeRow.createCell(3).setCellValue("Challan Type : " + (challan.getChallanType() != null ? challan.getChallanType().name() : "DELIVERED"));
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        rowNum++; // spacing

        // === ITEMS TABLE ===
        Row itemsHeaderRow = sheet.createRow(rowNum++);
        String[] headers = {"#", "Cylinder Name", "Type", "Product Sr.No", "Del. Qty", "Unit"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = itemsHeaderRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        int sr = 1;
        int totalQty = 0;
        List<ChallanItem> itemList = challan.getItems();

        if (itemList != null && !itemList.isEmpty()) {
            for (ChallanItem item : itemList) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(sr++);
                row.createCell(1).setCellValue(safe(item.getName()));
                row.createCell(2).setCellValue(safe(item.getType()));
                row.createCell(3).setCellValue(formatSerialNumbers(item.getSrNo()));

                int qty = challan.getChallanType() == ChallanType.DELIVERED 
                          ? item.getDeliveredQty() 
                          : item.getReceivedQty();
                totalQty += qty;
                row.createCell(4).setCellValue(qty);
                row.createCell(5).setCellValue("Nos");

                // Borders on data rows
                for (int i = 0; i < 6; i++) {
                    row.getCell(i).setCellStyle(borderStyle);
                }
            }
        } else {
            Row emptyRow = sheet.createRow(rowNum++);
            Cell emptyCell = emptyRow.createCell(0);
            emptyCell.setCellValue("No items found");
            sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 5));
        }

        // Total Quantity Row (merged 0-3 for label)
        Row totalRow = sheet.createRow(rowNum++);
        totalRow.createCell(0).setCellValue("Total Quantity");
        totalRow.getCell(0).setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 3));
        totalRow.createCell(4).setCellValue(totalQty);
        totalRow.createCell(5).setCellValue("");

        rowNum += 2; // spacing

        // === TERMS & CONDITIONS (left merged 0-2) + SIGNATURES (right merged 3-5) ===
        Row termsSignRow = sheet.createRow(rowNum++);
        Cell termsCell = termsSignRow.createCell(0);
        termsCell.setCellValue("GAS CYLINDER RULES 2004 & TERMS:");
        termsCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        Cell customerSignCell = termsSignRow.createCell(3);
        customerSignCell.setCellValue("Customer Signature");
        customerSignCell.setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        Row termsContentRow = sheet.createRow(rowNum++);
        termsContentRow.createCell(0).setCellValue("Terms & Conditions Applied");
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        termsContentRow.createCell(3).setCellValue("Name: " + safe(customer.getName()));
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        Row contactRow = sheet.createRow(rowNum++);
        contactRow.createCell(3).setCellValue("Contact: " + safe(customer.getContactNumber()));
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        // Blank space for signature (6 empty rows for ample space)
        for (int i = 0; i < 6; i++) {
            sheet.createRow(rowNum++);
        }

        Row underlineRow = sheet.createRow(rowNum++);
        underlineRow.createCell(3).setCellValue("___________________________");
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        rowNum += 2; // separator

        Row authCompanyRow = sheet.createRow(rowNum++);
        authCompanyRow.createCell(3).setCellValue("For SnowCool Trading Co.");
        authCompanyRow.getCell(3).setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        Row authSignRow = sheet.createRow(rowNum++);
        authSignRow.createCell(3).setCellValue("Authorised Signatory");
        authSignRow.getCell(3).setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        rowNum += 2; // spacing for footer

        // === FOOTER ===
        Row footerRow = sheet.createRow(rowNum++);
        footerRow.createCell(0).setCellValue("Ph: " + safe(profile != null ? profile.getMobileNumber() : "9876543212"));
        footerRow.getCell(0).setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 2));

        footerRow.createCell(3).setCellValue("Email: " + safe(profile != null ? profile.getEmailId() : "snowcool8@gmail.com"));
        footerRow.getCell(3).setCellStyle(boldStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 3, 5));

        // Auto-size columns
        for (int i = 0; i < 6; i++) {
            sheet.autoSizeColumn(i);
        }

        // Write to bytes
        workbook.write(baos);
        workbook.close();

        return baos.toByteArray();
    }
    
    public byte[] generateExcelForCustomerAndItem(Integer customerId, String itemName) throws Exception {
        // Fetch customer
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomException("Customer not found with ID: " + customerId, HttpStatus.NOT_FOUND));

        // Fetch only challans that contain the specific item
        List<Challan> challans = challanRepo.findChallansByCustomerAndSpecificItem(customerId, itemName);
        if (challans.isEmpty()) {
            throw new CustomException("No challans found for customer ID " + customerId + " with item: " + itemName, HttpStatus.NOT_FOUND);
        }

        // Load settings & profile (optional - for header info)
        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);

        // Create Excel workbook
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Passbook Statement");

            // Styles
            CellStyle boldStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            boldStyle.setFont(boldFont);

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(boldFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_50_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            CellStyle centerStyle = workbook.createCellStyle();
            centerStyle.setAlignment(HorizontalAlignment.CENTER);
            centerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle positiveStyle = workbook.createCellStyle();
            positiveStyle.setAlignment(HorizontalAlignment.CENTER);
            positiveStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
            positiveStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle negativeStyle = workbook.createCellStyle();
            negativeStyle.setAlignment(HorizontalAlignment.CENTER);
            negativeStyle.setFillForegroundColor(IndexedColors.LIGHT_ORANGE.getIndex());
            negativeStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            int rowNum = 0;

            // ==================== HEADER ====================
            Row headerRow = sheet.createRow(rowNum++);
            headerRow.createCell(0).setCellValue("SNOWCOOL TRADING CO.");
            headerRow.getCell(0).setCellStyle(boldStyle);

            sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 8));

            Row addressRow = sheet.createRow(rowNum++);
            addressRow.createCell(0).setCellValue(safe(profile != null ? profile.getAddress() : "-"));
            addressRow.createCell(0).setCellStyle(centerStyle);

            Row contactRow = sheet.createRow(rowNum++);
            contactRow.createCell(0).setCellValue("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "-"));
            contactRow.createCell(0).setCellStyle(centerStyle);

            Row emailRow = sheet.createRow(rowNum++);
            emailRow.createCell(0).setCellValue("Email: " + safe(profile != null ? profile.getEmailId() : "-"));
            emailRow.createCell(0).setCellStyle(centerStyle);

            // Customer & Item Info
            Row custInfoRow = sheet.createRow(rowNum++);
            custInfoRow.createCell(0).setCellValue("Statement For:");
            custInfoRow.getCell(0).setCellStyle(boldStyle);

            Row nameRow = sheet.createRow(rowNum++);
            nameRow.createCell(0).setCellValue(customer.getName());
            nameRow.getCell(0).setCellStyle(boldStyle);

            Row itemRow = sheet.createRow(rowNum++);
            itemRow.createCell(0).setCellValue("Item: " + itemName);

            Row contactInfoRow = sheet.createRow(rowNum++);
            contactInfoRow.createCell(0).setCellValue("Contact: " + safe(customer.getContactNumber()));

            Row addrInfoRow = sheet.createRow(rowNum++);
            addrInfoRow.createCell(0).setCellValue("Address: " + safe(customer.getAddress()));

            Row emailInfoRow = sheet.createRow(rowNum++);
            emailInfoRow.createCell(0).setCellValue("Email: " + safe(customer.getEmail()));

            // Empty row for spacing
            sheet.createRow(rowNum++);

            // ==================== TABLE HEADER ====================
            String[] headers = {"#", "Date", "Challan No.", "Type", "Item Name", "Opening Qty", "Del. Qty", "Rec. Qty", "Closing Balance"};
            Row tableHeader = sheet.createRow(rowNum++);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = tableHeader.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // ==================== TABLE DATA ====================
            int serialNo = 1;
            for (Challan ch : challans) {
                boolean isDelivered = ch.getChallanType() == ChallanType.DELIVERED;

                for (ChallanItem item : ch.getItems()) {
                    if (!item.getName().equalsIgnoreCase(itemName)) {
                        continue; // Skip non-matching items
                    }

                    Row row = sheet.createRow(rowNum++);

                    row.createCell(0).setCellValue(serialNo++);
                    row.createCell(1).setCellValue(formatDate(ch.getDate()));
                    row.createCell(2).setCellValue(ch.getChallanNumber());
                    row.createCell(3).setCellValue(isDelivered ? "DELIVERED" : "RECEIVED");

                    row.createCell(4).setCellValue(item.getName());

                    // Opening Qty
                    Cell openingCell = row.createCell(5);
                    openingCell.setCellValue(item.getOpeningBalance());
                    openingCell.setCellStyle(centerStyle);

                    // Delivered Qty (only for DELIVERED)
                    Cell delCell = row.createCell(6);
                    delCell.setCellValue(isDelivered && item.getDeliveredQty() > 0 ? item.getDeliveredQty() : 0);
                    delCell.setCellStyle(centerStyle);

                    // Received Qty (only for RECEIVED, with negative sign)
                    Cell recCell = row.createCell(7);
                    String recQtyDisplay = "-";
                    if (!isDelivered && item.getReceivedQty() > 0) {
                        recQtyDisplay = "-" + item.getReceivedQty();
                    }
                    recCell.setCellValue(recQtyDisplay);
                    recCell.setCellStyle(centerStyle);

                    // Closing Balance (with color)
                    Cell closingCell = row.createCell(8);
                    closingCell.setCellValue(item.getClosingBalance());
                    closingCell.setCellStyle(item.getClosingBalance() >= 0 ? positiveStyle : negativeStyle);
                }
            }

            // Auto-size columns
            for (int i = 0; i < 9; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(baos);
            return baos.toByteArray();
        }
    }
    
    public byte[] generateDeliveredChallansExcel(List<ChallanDTO> list) throws Exception {

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("All Challans Statement");

            // Header
            Row header = sheet.createRow(0);
            String[] columns = {
                    "#", "Challan Number", "Date",
                    "Product Name", "Type",
                    "Delivered Qty", "Received Qty", "Balance"
            };
            for (int i = 0; i < columns.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(columns[i]);
            }

            // Data rows
            int rowNum = 1;
            int serialCounter = 1;
            long totalDelivered = 0, totalReceived = 0, totalBalance = 0;

            for (ChallanDTO challan : list) {
                for (ChallanItemDTO item : challan.getItems()) {
                    Row row = sheet.createRow(rowNum++);


                    row.createCell(0).setCellValue(serialCounter++);
                    row.createCell(1).setCellValue(challan.getChallanNumber());
                    row.createCell(2).setCellValue(challan.getDate());
                    row.createCell(3).setCellValue(item.getName());
                    row.createCell(4).setCellValue(item.getType().toString());
                    row.createCell(5).setCellValue(item.getDeliveredQty());
                    row.createCell(6).setCellValue(item.getReceivedQty());

                    int balance = item.getDeliveredQty() - item.getReceivedQty();
                    row.createCell(7).setCellValue(balance);

                    totalDelivered += item.getDeliveredQty();
                    totalReceived += item.getReceivedQty();
                    totalBalance += balance;
                }
            }

            // Grand total row
            Row totRow = sheet.createRow(rowNum + 1);
            totRow.createCell(3).setCellValue("Grand Totals");
            totRow.createCell(5).setCellValue(totalDelivered);
            totRow.createCell(6).setCellValue(totalReceived);
            totRow.createCell(7).setCellValue(totalBalance);

            // Auto-size columns
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Write into a byte array
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                workbook.write(out);
                return out.toByteArray();
            }
        }
    }

    /**
     * Sanitizes sheet name to remove invalid characters and ensure it fits Excel limits
     */
    private String sanitizeSheetName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "Challan";
        }

        // Replace invalid characters: / \ ? * [ ] :
        String sanitized = name.replaceAll("[/\\\\?*\\[\\]:]", "-")
                .replaceAll("\\s+", "_") // spaces to underscores
                .trim();

        // Excel sheet name max length is 31 characters
        return sanitized.substring(0, Math.min(31, sanitized.length()));
    }

    // ====================== HELPERS (unchanged) ======================
    private String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s.trim();
    }

    private String formatDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "-";
        try {
            return LocalDate.parse(dateStr).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private String formatSerialNumbers(String[] srNos) {
        if (srNos == null || srNos.length == 0) return "-";
        return String.join(" / ", srNos);
    }
}