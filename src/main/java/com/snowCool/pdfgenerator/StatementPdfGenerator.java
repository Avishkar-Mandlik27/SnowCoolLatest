package com.snowCool.pdfgenerator;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.*;
import com.itextpdf.layout.properties.*;
import com.snowCool.exception.CustomException;
import com.snowCool.model.*;
import com.snowCool.repositories.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class StatementPdfGenerator {

    private static final Logger log = LoggerFactory.getLogger(StatementPdfGenerator.class);

    @Autowired private ApplicationSettingsRepository appRepo;
    @Autowired private ChallanRepository challanRepo;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private ProfileRepository profileRepo;

    public byte[] generatePdfBytes(int customerId) throws Exception {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomException("Customer not found", HttpStatus.NOT_FOUND));


        List<Challan> challans = challanRepo.findByCustomerIdAndDateRangeWithItems(customerId);
        if (challans.isEmpty()) throw new CustomException("Challans not found", HttpStatus.NOT_FOUND);

        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);

        return generateStatementPdf(customer, challans, settings, profile);
    }

    private byte[] generateStatementPdf(Customer customer, List<Challan> challans,
                                        ApplicationSettings settings, Profile profile
                                        ) throws Exception {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdf = new PdfDocument(writer);
        Document doc = new Document(pdf, PageSize.A4);
        doc.setMargins(12, 15, 12, 15);

        var font = PdfFontFactory.createFont(com.itextpdf.io.font.constants.StandardFonts.HELVETICA);
        var bold = PdfFontFactory.createFont(com.itextpdf.io.font.constants.StandardFonts.HELVETICA_BOLD);

        Table outer = new Table(1).useAllAvailableWidth()
                .setBorder(new SolidBorder(ColorConstants.BLACK, 2f))
                .setMarginTop(8);

        // ====================== HEADER ======================
        Table headerHelper = new Table(UnitValue.createPercentArray(new float[]{25f, 50f, 25f}))
    			.useAllAvailableWidth()
    			.setBorder(Border.NO_BORDER)
    			.setFixedLayout()
    			.setHeight(UnitValue.createPointValue(120f)) // ← THIS IS THE KEY: Fixed height!
    			.setBorderBottom(new SolidBorder(ColorConstants.BLACK, 1f));

    			// LEFT — LOGO (25%)
    			Cell leftCell = new Cell()
    			.setHeight(120f) // Full height
    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
    			.setTextAlignment(TextAlignment.CENTER)
    			.setBorder(Border.NO_BORDER)
    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f)) // Full line
    			.setPadding(10);

    			Image logo = safeImage(settings != null ? settings.getLogoBase64() : null, 150, 150);
    			if (logo != null) {
    			logo.setAutoScale(true);
    			logo.setMaxWidth(UnitValue.createPercentValue(92));
    			leftCell.add(logo);
    			} else {
    			leftCell.add(new Paragraph("SNOWCOOL\nTRADING CO.")
    				.setFont(bold).setFontSize(18)
    			.setTextAlignment(TextAlignment.CENTER));
    			}
    			headerHelper.addCell(leftCell);

    			// MIDDLE — COMPANY INFO (50%)
    			Cell middleCell = new Cell()
    			.setHeight(120f)
    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
    			.setPaddingLeft(20)
    			.setPaddingRight(20)
    			.setBorder(Border.NO_BORDER)
    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f))
    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f));
    			
    			Paragraph companyInfo = new Paragraph()
    			.setFont(bold)
    			.setFontSize(10.5f)
    			.setMultipliedLeading(1.35f)
    			.add(new Text("SNOWCOOL TRADING CO.\n").setFontSize(16))
    			.add(new Text(safe(profile != null ? profile.getAddress() : "-") + "\n"))
    			.add(new Text("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "-") + "\n"))
    			.add(new Text("e-mail: " + safe(profile != null ? profile.getEmailId() : "-")))
    			.setTextAlignment(TextAlignment.LEFT);

    			middleCell.add(companyInfo);
    			headerHelper.addCell(middleCell);

    		// RIGHT — TITLE (25%)
    			Cell rightCell = new Cell()
    			.setHeight(120f)
    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
    			.setTextAlignment(TextAlignment.CENTER)
    			.setPadding(15)
    			.setBorder(Border.NO_BORDER)
    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f));

    			  Paragraph title = new Paragraph()
    		                .add(new Text("ORIGINAL FOR RECIPIENT\n").setFont(bold).setFontSize(12))
    		                .add(new Text("PASSBOOK STATEMENT").setFont(bold).setFontSize(16))
    		                .setTextAlignment(TextAlignment.CENTER).setMargin(0);
    		        rightCell.add(title)
    		                .setBorderLeft(new SolidBorder(1f))
    		                .setVerticalAlignment(VerticalAlignment.MIDDLE);

    		     headerHelper.addCell(rightCell);  
    			// Add to outer
    			outer.addCell(new Cell()
    				.add(headerHelper)
    			.setBorder(Border.NO_BORDER));

        // ====================== CUSTOMER + CYLINDER SUMMARY ======================
        Table custShip = new Table(UnitValue.createPercentArray(new float[]{1, 1})).useAllAvailableWidth();

        Paragraph deliveryTo = new Paragraph()
                .add(new Text("Statement For:\n").setFont(bold).setFontSize(9))
                .add(new Text(safe(customer.getName())).setFont(bold).setFontSize(9)).add("\n")
                .add("Ph no. " + safe(customer.getContactNumber())).add("\n")
                .add("E-mail : " + safe(customer.getEmail())).add("\n")
                .add(safe(customer.getAddress())).add("\n")
                .add("State: MAHARASHTRA\nState Code: 27, Country: IN").setFontSize(9);
        custShip.addCell(new Cell().add(deliveryTo).setPadding(8));

        // Cylinder Summary Table
        Paragraph shippingTo = new Paragraph()
                .add(new Text(customer.getName() +" Inventory").setFont(bold).setFontSize(9).setTextAlignment(TextAlignment.CENTER));


     // Cylinder Summary Table – now 4 columns: Name | Delivered | Received | Current Balance
        Map<String, CylinderTotalExtended> cylinderTotals = new LinkedHashMap<>();

        for (CustomerInventory inv : customer.getInventoryItems()) {
            if (inv.getGoodsName() == null) continue;

            String displayName = inv.getGoodsName(); // or formatItemName(inv.getGoodsName(), null)

            CylinderTotalExtended ct = cylinderTotals.computeIfAbsent(displayName, CylinderTotalExtended::new);

            // Cumulative delivered & received
            ct.delivered = inv.getQtyDelivered() != null ? inv.getQtyDelivered() : 0;
            ct.received  = inv.getQtyReceived() != null ? inv.getQtyReceived() : 0;

            // Current balance – trust the stored value (most reliable)
            ct.currentBalance = inv.getQtyBalance() != null ? inv.getQtyBalance() : 0;
            // Note: We no longer need opening balance in this summary
        }

        // ────────────────────────────────────────────────────────────────
        // Table – now only 4 columns
        Table cylinderTotalTable = new Table(UnitValue.createPercentArray(new float[]{4f, 2.5f, 2.5f, 3f}))
            .useAllAvailableWidth()
            .setMarginTop(12)
            .setFontSize(10);

        var boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
        var regularFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

        // Headers – 4 columns
        cylinderTotalTable.addHeaderCell(new Cell()
            .add(new Paragraph("Cylinder Name").setFont(boldFont))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        cylinderTotalTable.addHeaderCell(new Cell()
            .add(new Paragraph("Delivered").setFont(boldFont))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        cylinderTotalTable.addHeaderCell(new Cell()
            .add(new Paragraph("Received").setFont(boldFont))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        cylinderTotalTable.addHeaderCell(new Cell()
            .add(new Paragraph("Current Balance").setFont(boldFont))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        int grandTotalBalance = 0;

        for (CylinderTotalExtended ct : cylinderTotals.values()) {
            grandTotalBalance += ct.currentBalance;

            cylinderTotalTable.addCell(new Cell()
                .add(new Paragraph(ct.name).setFont(regularFont))
                .setTextAlignment(TextAlignment.LEFT)
                .setPaddingLeft(8));

            cylinderTotalTable.addCell(new Cell()
                .add(new Paragraph(String.valueOf(ct.delivered)).setFont(regularFont))
                .setTextAlignment(TextAlignment.CENTER));

            cylinderTotalTable.addCell(new Cell()
                .add(new Paragraph(String.valueOf(ct.received)).setFont(regularFont))
                .setTextAlignment(TextAlignment.CENTER));

            // Color-code current balance
            Color balanceColor = ct.currentBalance > 0 ? new DeviceRgb(220, 40, 40)     // red = customer has cylinders
                               : ct.currentBalance < 0 ? new DeviceRgb(0, 140, 0)      // green = company to receive back
                               : ColorConstants.BLACK;

            cylinderTotalTable.addCell(new Cell()
                .add(new Paragraph(String.valueOf(ct.currentBalance))
                    .setFont(boldFont)
                    .setFontColor(balanceColor))
                .setTextAlignment(TextAlignment.CENTER));
        }

        // Grand Total row – now spans 3 columns + total
        cylinderTotalTable.addCell(new Cell(1, 3)
            .add(new Paragraph("Total Cylinders Balance").setFont(boldFont).setFontSize(11))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.RIGHT)
            .setPadding(6));

        cylinderTotalTable.addCell(new Cell()
            .add(new Paragraph(String.valueOf(grandTotalBalance))
                .setFont(boldFont)
                .setFontSize(11))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        // Add to parent elements (unchanged)
        shippingTo.add(cylinderTotalTable);
        custShip.addCell(new Cell().add(shippingTo).setPadding(8));
        outer.addCell(new Cell().add(custShip).setBorder(Border.NO_BORDER));
        // ====================== DETAILED ITEMS TABLE ======================
     // ====================== DETAILED ITEMS TABLE ======================
     // ====================== DETAILED ITEMS TABLE ======================
        Table items = new Table(new float[]{0.5f, 1.6f, 1.8f, 1.2f, 2.4f, 1.4f, 1.4f, 1.6f, 1.8f})
                .useAllAvailableWidth()
                .setMarginTop(20)
                .setFontSize(9);

        // Headers (9 columns)
        String[] headers = {
            "#", "Date", "Challan No.", "Type", "Cylinder Name",
            "Opening Bal.", "Delivered Qty", "Received Qty", "Closing Bal."
        };

        for (String h : headers) {
            items.addHeaderCell(new Cell()
                .add(new Paragraph(h).setFont(bold).setFontSize(9))
                .setBackgroundColor(ColorConstants.LIGHT_GRAY)
                .setTextAlignment(TextAlignment.CENTER)
                .setPadding(6));
        }

        int serialNo = 1;
        int grandTotalDelivered = 0;
        int grandTotalReceived = 0;

        // Real current outstanding from inventory (source of truth for grand total)
        int realTotalOutstanding = customer.getInventoryItems().stream()
            .mapToInt(inv -> inv.getQtyBalance() != null ? inv.getQtyBalance() : 0)
            .sum();

        for (Challan ch : challans) {
            boolean isDelivered = ch.getChallanType() == ChallanType.DELIVERED;

            for (ChallanItem item : ch.getItems()) {
                int deliveredQty = isDelivered ? item.getDeliveredQty() : 0;
                int receivedQty = isDelivered ? 0 : item.getReceivedQty();

                // Skip zero-movement rows (cleaner PDF)
                if (deliveredQty == 0 && receivedQty == 0) {
                    continue;
                }

                grandTotalDelivered += deliveredQty;
                grandTotalReceived += receivedQty;

                String displayName = nullToDash(item.getName());
                String challanNo = nullToDash(ch.getChallanNumber());
                String dateStr = formatDate(ch.getDate());
                String typeText = isDelivered ? "Delivered" : "Received";

                String openingStr = nullToDash(item.getOpeningBalance());
                
                // Show actual closing balance – positive, negative or zero
                int closingBalance = item.getClosingBalance();
                String closingStr = String.valueOf(closingBalance);

                // Color-code based on real value
                Color closingColor = closingBalance > 0 ? new DeviceRgb(220, 40, 40)      // red = customer has cylinders
                                   : closingBalance < 0 ? new DeviceRgb(0, 140, 0)       // green = company to receive back
                                   : ColorConstants.BLACK;

                // Row content
                items.addCell(new Cell().add(new Paragraph(String.valueOf(serialNo++)).setTextAlignment(TextAlignment.CENTER)));
                items.addCell(new Cell().add(new Paragraph(dateStr)));
                items.addCell(new Cell().add(new Paragraph(challanNo)));
                items.addCell(new Cell()
                    .add(new Paragraph(typeText))
                    .setTextAlignment(TextAlignment.CENTER)
                    .setFontColor(isDelivered ? new DeviceRgb(220, 80, 0) : new DeviceRgb(0, 140, 0)));

                items.addCell(new Cell().add(new Paragraph(displayName)));
                items.addCell(new Cell().add(new Paragraph(openingStr)).setTextAlignment(TextAlignment.CENTER));
                items.addCell(new Cell().add(new Paragraph(String.valueOf(deliveredQty))).setTextAlignment(TextAlignment.CENTER));
                items.addCell(new Cell().add(new Paragraph(String.valueOf(receivedQty))).setTextAlignment(TextAlignment.CENTER));

                items.addCell(new Cell()
                    .add(new Paragraph(closingStr)
                        .setFont(bold)
                        .setFontColor(closingColor))
                    .setTextAlignment(TextAlignment.CENTER));
            }
        }

        // ====================== GRAND TOTAL ROW ======================
        items.addCell(new Cell(1, 5)  // span up to Cylinder Name
            .add(new Paragraph("TOTAL CYLINDERS OUTSTANDING (Current Stock)")
                .setFont(bold)
                .setFontSize(10))
            .setTextAlignment(TextAlignment.RIGHT)
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setPadding(8));

        items.addCell(new Cell()  // Opening column - empty
            .add(new Paragraph("-").setFont(bold))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        items.addCell(new Cell()
            .add(new Paragraph(String.valueOf(grandTotalDelivered)).setFont(bold))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        items.addCell(new Cell()
            .add(new Paragraph(String.valueOf(grandTotalReceived)).setFont(bold))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        // Real inventory total with color
        Color totalColor = realTotalOutstanding > 0 ? new DeviceRgb(220, 40, 40)
                           : realTotalOutstanding < 0 ? new DeviceRgb(0, 140, 0)
                           : ColorConstants.BLACK;

        items.addCell(new Cell()
            .add(new Paragraph(String.valueOf(realTotalOutstanding))
                .setFont(bold)
                .setFontColor(totalColor))
            .setBackgroundColor(ColorConstants.LIGHT_GRAY)
            .setTextAlignment(TextAlignment.CENTER));

        // Final document assembly
        doc.add(outer);
        doc.add(items);
        doc.close();
        return baos.toByteArray();
    }
    
    
    public byte[] generateSingelChallanPdfBytes(String challanNumber) throws Exception {
    	
    	Challan challan = challanRepo.findChallanByChallanNumberWithItems(challanNumber).orElse(null);
    	
    	if(challan == null)
    	{
    		throw new CustomException("Challan with Number Not Found" , HttpStatus.NOT_FOUND);
    	}
    	
    	
        Customer customer = challan.getCustomer();

        List<Challan> challans = challanRepo.findByCustomerIdAndDateRangeWithItems(customer.getId());
        if (challans.isEmpty()) throw new CustomException("Challans not found", HttpStatus.NOT_FOUND);

        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);

        return generateStatementPdf(customer, challans, settings, profile);
    }
    
    
    public byte[] generateMultiplePdfBytes(List<Challan> challansList) throws Exception {
//        Customer customer = customerRepository.findById(customerId)
//                .orElseThrow(() -> new CustomException("Customer not found", HttpStatus.NOT_FOUND));

//        String fromStr = fromDate.format(DateTimeFormatter.ISO_LOCAL_DATE);
//        String toStr = toDate.format(DateTimeFormatter.ISO_LOCAL_DATE);

//        List<Challan> challans = challanRepo.findByCustomerIdAndDateRangeWithItems(customerId, fromStr, toStr);
//        if (challans.isEmpty()) throw new CustomException("Challans not found", HttpStatus.NOT_FOUND);

        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);
        if (profile == null) {
            log.warn("Profile with ID 1 not found! Using fallback values.");
        }

        return generateStatementPdfForMultiple(challansList, settings, profile);
    }

   private byte[] generateStatementPdfForMultiple(List<Challan> challans, ApplicationSettings settings, Profile profile) throws Exception {
	
	ByteArrayOutputStream baos = new ByteArrayOutputStream();
	PdfWriter writer = new PdfWriter(baos);
	PdfDocument pdf = new PdfDocument(writer);
	Document doc = new Document(pdf, PageSize.A4);
	doc.setMargins(12, 15, 12, 15);
	
	PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
	PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
	
	Table outer = new Table(1).useAllAvailableWidth()
	.setBorder(new SolidBorder(ColorConstants.BLACK, 2f))
	.setMarginTop(8);
	
	// ====================== HEADER ======================
	Table headerHelper = new Table(UnitValue.createPercentArray(new float[]{25f, 50f, 25f}))
			.useAllAvailableWidth()
			.setBorder(Border.NO_BORDER)
			.setFixedLayout()
			.setHeight(UnitValue.createPointValue(120f)) // ← THIS IS THE KEY: Fixed height!
			.setBorderBottom(new SolidBorder(ColorConstants.BLACK, 1f));

			// LEFT — LOGO (25%)
			Cell leftCell = new Cell()
			.setHeight(120f) // Full height
			.setVerticalAlignment(VerticalAlignment.MIDDLE)
			.setTextAlignment(TextAlignment.CENTER)
			.setBorder(Border.NO_BORDER)
			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f)) // Full line
			.setPadding(10);

			Image logo = safeImage(settings != null ? settings.getLogoBase64() : null, 150, 150);
			if (logo != null) {
			logo.setAutoScale(true);
			logo.setMaxWidth(UnitValue.createPercentValue(92));
			leftCell.add(logo);
			} else {
			leftCell.add(new Paragraph("SNOWCOOL\nTRADING CO.")
				.setFont(bold).setFontSize(18)
			.setTextAlignment(TextAlignment.CENTER));
			}
			headerHelper.addCell(leftCell);

			// MIDDLE — COMPANY INFO (50%)
			Cell middleCell = new Cell()
			.setHeight(120f)
			.setVerticalAlignment(VerticalAlignment.MIDDLE)
			.setPaddingLeft(20)
			.setPaddingRight(20)
			.setBorder(Border.NO_BORDER)
			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f))
			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f));
			
			Paragraph companyInfo = new Paragraph()
			.setFont(bold)
			.setFontSize(10.5f)
			.setMultipliedLeading(1.35f)
			.add(new Text("SNOWCOOL TRADING CO.\n").setFontSize(16))
			.add(new Text(safe(profile != null ? profile.getAddress() : "-") + "\n"))
			.add(new Text("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "-") + "\n"))
			.add(new Text("e-mail: " + safe(profile != null ? profile.getEmailId() : "-")))
			.setTextAlignment(TextAlignment.LEFT);

			middleCell.add(companyInfo);
			headerHelper.addCell(middleCell);

		// RIGHT — TITLE (25%)
			Cell rightCell = new Cell()
			.setHeight(120f)
			.setVerticalAlignment(VerticalAlignment.MIDDLE)
			.setTextAlignment(TextAlignment.CENTER)
			.setPadding(15)
			.setBorder(Border.NO_BORDER)
			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f));

			  Paragraph title = new Paragraph()
		                .add(new Text("ORIGINAL FOR RECIPIENT\n").setFont(bold).setFontSize(12))
		                .add(new Text("PASSBOOK STATEMENT").setFont(bold).setFontSize(16))
		                .setTextAlignment(TextAlignment.CENTER).setMargin(0);
		        rightCell.add(title)
		                .setBorderLeft(new SolidBorder(1f))
		                .setVerticalAlignment(VerticalAlignment.MIDDLE);

		     headerHelper.addCell(rightCell);  
			// Add to outer
			outer.addCell(new Cell()
				.add(headerHelper)
			.setBorder(Border.NO_BORDER));
			
			
	
	
	// ====================== DETAILED ITEMS TABLE ======================
	Table itemsTable = new Table(new float[]{0.6f, 2.2f, 1.5f, 1.8f, 2.2f, 1.2f, 1.2f, 1.3f})
	.useAllAvailableWidth()
	.setMarginTop(15)
	.setFontSize(9);
	
	// Table Header
	String[] headers = {"#",  "Challan No." , "Date",  "Product Name", "Type", "Delivered Qty", "Received Qty", "Balance"};
	for (String h : headers) {
	itemsTable.addHeaderCell(new Cell()
	.add(new Paragraph(h).setFont(bold).setFontSize(9))
	.setBackgroundColor(ColorConstants.LIGHT_GRAY)
	.setTextAlignment(TextAlignment.CENTER)
	.setPadding(6));
	}
	
	int serialNo = 1;
	int runningBalance = 0;
	int grandDelivered = 0;
	int grandReceived = 0;
	
	for (Challan challan : challans) {
	if (challan == null || challan.getItems() == null || challan.getItems().isEmpty()) {
	continue;
	}
	
	String customerName = challan.getCustomer() != null ? challan.getCustomer().getName() : "Unknown Customer";
	String challanNo = safe(challan.getChallanNumber());
	String dateStr = formatDate(challan.getDate());
	boolean isDelivered = challan.getChallanType() == ChallanType.DELIVERED; // Adjust enum name if different
	String typeText = isDelivered ? "Delivered" : "Received";
	Color typeColor = isDelivered ?new DeviceRgb(220, 90, 0)      // Darker orange (rich burnt orange)
		    : new DeviceRgb(0, 160, 0);
	
	for (ChallanItem item : challan.getItems()) {
	String productName = safe(item.getName());
	int delQty = item.getDeliveredQty();
	int recQty = item.getReceivedQty();
	
	// Update running and grand totals
	if (isDelivered) {
	runningBalance += delQty;
	grandDelivered += delQty;
	} else {
	runningBalance -= recQty;
	grandReceived += recQty;
	}
	
			itemsTable.addCell(new Cell().add(new Paragraph(String.valueOf(serialNo++)).setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(challanNo).setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(dateStr).setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(productName)));
			itemsTable.addCell(new Cell().add(new Paragraph(typeText).setFontColor(typeColor).setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(isDelivered ? String.valueOf(delQty) : "-").setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(!isDelivered ? String.valueOf(recQty) : "-").setTextAlignment(TextAlignment.CENTER)));
			itemsTable.addCell(new Cell().add(new Paragraph(String.valueOf(runningBalance)).setFont(bold).setTextAlignment(TextAlignment.CENTER)));
		}
		}
	
		outer.addCell(new Cell().add(itemsTable).setBorder(Border.NO_BORDER).setMarginBottom(20));
	
	// ====================== GRAND TOTAL BOX ======================
		float tableWidthPercent = 80f;
		Table grandTotalBox = new Table(UnitValue.createPercentArray(new float[]{100}))
		.setWidth(UnitValue.createPercentValue(tableWidthPercent))
		.setFixedLayout()
		.setHorizontalAlignment(HorizontalAlignment.CENTER)
		.setMarginTop(25)
		.setMarginBottom(25)
		.setBorder(new SolidBorder(ColorConstants.BLACK, 1.5f))
		.setBackgroundColor(new DeviceRgb(248, 249, 250));
	
		grandTotalBox.addHeaderCell(new Cell()
			.add(new Paragraph("GRAND TOTAL CYLINDERS OUTSTANDING")
			.setFont(bold).setFontSize(12).setTextAlignment(TextAlignment.CENTER))
		.setBackgroundColor(ColorConstants.LIGHT_GRAY)
		.setPadding(10)
		.setBorder(Border.NO_BORDER));
	
		Table valuesTable = new Table(UnitValue.createPercentArray(new float[]{50, 50}))
		.useAllAvailableWidth()
		.setFontSize(11);
	
		valuesTable.addCell(new Cell().add(new Paragraph("Delivered Qty").setFont(bold)).setTextAlignment(TextAlignment.CENTER).setPadding(8));
		valuesTable.addCell(new Cell().add(new Paragraph(String.valueOf(grandDelivered)).setFont(bold)).setTextAlignment(TextAlignment.CENTER).setPadding(8));
	
		valuesTable.addCell(new Cell().add(new Paragraph("Received Qty").setFont(bold)).setTextAlignment(TextAlignment.CENTER).setPadding(8));
		valuesTable.addCell(new Cell().add(new Paragraph(String.valueOf(grandReceived)).setFont(bold)).setTextAlignment(TextAlignment.CENTER).setPadding(8));
	
		valuesTable.addCell(new Cell().add(new Paragraph("Balance").setFont(bold)).setTextAlignment(TextAlignment.CENTER).setPadding(8));
		valuesTable.addCell(new Cell().add(new Paragraph(String.valueOf(grandDelivered - grandReceived))
			.setFont(bold).setFontColor((grandDelivered - grandReceived) >= 0 ? ColorConstants.RED : new DeviceRgb(0, 180, 0)))
			.setTextAlignment(TextAlignment.CENTER).setPadding(8));
	
		grandTotalBox.addCell(new Cell().add(valuesTable).setBorder(Border.NO_BORDER).setPadding(10));
	
		doc.add(outer);
		doc.add(grandTotalBox); // Added outside outer to ensure proper centering
	
		doc.close();
		return baos.toByteArray();
	}
	    
	    /**
	     * New method called from frontend with only ONE delivered challan number
	     * It will show that delivery + all its returns (received challans) in sequence
	     */
	    public byte[] generatePdfByDeliveredChallanNo(String deliveredChallanNo) throws Exception {
	
	        // 1. Find the main DELIVERED challan
	        Challan mainChallan = challanRepo.findChallanByChallanNumberWithItems(deliveredChallanNo)
	                .orElseThrow(() -> new CustomException("Delivered Challan not found: " + deliveredChallanNo, HttpStatus.NOT_FOUND));
	
//	        if (mainChallan.getChallanType() != ChallanType.DELIVERED) {
//	            throw new CustomException("Challan " + deliveredChallanNo + " is not a DELIVERY challan", HttpStatus.BAD_REQUEST);
//	        }
	
	        // 2. Fetch all received/return challans linked via receivedChallanNos[]
	        List<Challan> relatedReceivedChallans = new ArrayList<>();
//	        List<String> receivedNos = mainChallan.getReceivedChallanNos();
//	
//	        if (receivedNos != null && !receivedNos.isEmpty()) {
//	            for (String no : receivedNos) {
//	                challanRepo.findChallanByChallanNumberWithItems(no).ifPresent(relatedReceivedChallans::add);
//	            }
//	        }
	
	        // 3. Prepare list: first the delivered, then all received ones
	        List<Challan> displayOrder = new ArrayList<>();
	        displayOrder.add(mainChallan);                   // First row = delivery
	        displayOrder.addAll(relatedReceivedChallans);    // Then all returns
	
	        // 4. Get settings & profile
	        ApplicationSettings settings = appRepo.findById(1).orElse(null);
	        Profile profile = profileRepo.findById(1).orElse(null);
	
	        // 5. Reuse or create a focused PDF generator for this use case
	        return generateStatementForSingleDeliveryAndReturns(
	                mainChallan.getCustomer(),
	                displayOrder,
	                settings,
	                profile
	        );
	    }
    
    
	    private byte[] generateStatementForSingleDeliveryAndReturns(
	            Customer customer,
	            List<Challan> challansInOrder, // Already sorted chronologically: date ASC, id ASC
	            ApplicationSettings settings,
	            Profile profile) throws Exception {

	        ByteArrayOutputStream baos = new ByteArrayOutputStream();
	        PdfWriter writer = new PdfWriter(baos);
	        PdfDocument pdf = new PdfDocument(writer);
	        Document doc = new Document(pdf, PageSize.A4);
	        doc.setMargins(15, 20, 15, 20);

	        PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
	        PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);

	        // Outer container
	        Table outer = new Table(1).useAllAvailableWidth()
	                .setBorder(new SolidBorder(ColorConstants.BLACK, 2))
	                .setMarginBottom(20);

	        // ==================== HEADER (unchanged) ====================
	        Table headerHelper = new Table(UnitValue.createPercentArray(new float[]{25f, 50f, 25f}))
	    			.useAllAvailableWidth()
	    			.setBorder(Border.NO_BORDER)
	    			.setFixedLayout()
	    			.setHeight(UnitValue.createPointValue(120f)) // ← THIS IS THE KEY: Fixed height!
	    			.setBorderBottom(new SolidBorder(ColorConstants.BLACK, 1f));

	    			// LEFT — LOGO (25%)
	    			Cell leftCell = new Cell()
	    			.setHeight(120f) // Full height
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setTextAlignment(TextAlignment.CENTER)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f)) // Full line
	    			.setPadding(10);

	    			Image logo = safeImage(settings != null ? settings.getLogoBase64() : null, 150, 150);
	    			if (logo != null) {
	    			logo.setAutoScale(true);
	    			logo.setMaxWidth(UnitValue.createPercentValue(92));
	    			leftCell.add(logo);
	    			} else {
	    			leftCell.add(new Paragraph("SNOWCOOL\nTRADING CO.")
	    				.setFont(bold).setFontSize(18)
	    			.setTextAlignment(TextAlignment.CENTER));
	    			}
	    			headerHelper.addCell(leftCell);

	    			// MIDDLE — COMPANY INFO (50%)
	    			Cell middleCell = new Cell()
	    			.setHeight(120f)
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setPaddingLeft(20)
	    			.setPaddingRight(20)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f))
	    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f));
	    			
	    			Paragraph companyInfo = new Paragraph()
	    			.setFont(bold)
	    			.setFontSize(10.5f)
	    			.setMultipliedLeading(1.35f)
	    			.add(new Text("SNOWCOOL TRADING CO.\n").setFontSize(16))
	    			.add(new Text(safe(profile != null ? profile.getAddress() : "-") + "\n"))
	    			.add(new Text("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "-") + "\n"))
	    			.add(new Text("e-mail: " + safe(profile != null ? profile.getEmailId() : "-")))
	    			.setTextAlignment(TextAlignment.LEFT);

	    			middleCell.add(companyInfo);
	    			headerHelper.addCell(middleCell);

	    		// RIGHT — TITLE (25%)
	    			Cell rightCell = new Cell()
	    			.setHeight(120f)
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setTextAlignment(TextAlignment.CENTER)
	    			.setPadding(15)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f));

	    			  Paragraph title = new Paragraph()
	    		                .add(new Text("ORIGINAL FOR RECIPIENT\n").setFont(bold).setFontSize(12))
	    		                .add(new Text("PASSBOOK STATEMENT").setFont(bold).setFontSize(16))
	    		                .setTextAlignment(TextAlignment.CENTER).setMargin(0);
	    		        rightCell.add(title)
	    		                .setBorderLeft(new SolidBorder(1f))
	    		                .setVerticalAlignment(VerticalAlignment.MIDDLE);

	    		     headerHelper.addCell(rightCell);  
	    			// Add to outer
	    			outer.addCell(new Cell()
	    				.add(headerHelper)
	    			.setBorder(Border.NO_BORDER));
	    			
	        

//	        outer.addCell(new Cell().add(header).setBorder(Border.NO_BORDER));

	        // ==================== CUSTOMER INFO ====================
	        Paragraph custInfo = new Paragraph()
	                .add(new Text("Statement For:\n").setFont(bold).setFontSize(11))
	                .add(new Text(customer.getName() + "\n").setFont(bold).setFontSize(12))
	                .add("Contact: " + safe(customer.getContactNumber()) + "\n")
	                .add("Address: " + safe(customer.getAddress()) + "\n")
	                .add("Email: " + safe(customer.getEmail()))
	                .setFontSize(10);
	        outer.addCell(new Cell().add(custInfo).setPadding(10).setBorder(Border.NO_BORDER));

	        // ==================== DETAILED PASSBOOK TABLE ====================
	        Table table = new Table(new float[]{0.6f, 1.8f, 2.2f, 1.8f, 2.8f, 1.8f, 1.8f, 1.8f, 2f})
	                .useAllAvailableWidth()
	                .setMarginTop(15)
	                .setFontSize(9.5f);

	        // Updated column headers in your requested order
	        String[] headers = {"#", "Date", "Challan No.", "Type", "Item Name", "Opening Qty", "Del. Qty", "Rec. Qty", "Closing Balance"};
	        for (String h : headers) {
	            table.addHeaderCell(new Cell()
	                    .add(new Paragraph(h).setFont(bold))
	                    .setBackgroundColor(ColorConstants.LIGHT_GRAY)
	                    .setTextAlignment(TextAlignment.CENTER)
	                    .setPadding(6));
	        }

	        int srNo = 1;

	        for (Challan ch : challansInOrder) {
	            boolean isDelivered = ch.getChallanType() == ChallanType.DELIVERED;

	            for (ChallanItem item : ch.getItems()) {
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(srNo++)).setTextAlignment(TextAlignment.CENTER)));
	                table.addCell(new Cell().add(new Paragraph(formatDate(ch.getDate()))));
	                table.addCell(new Cell().add(new Paragraph(ch.getChallanNumber())));
	                table.addCell(new Cell().add(new Paragraph(isDelivered ? "DELIVERED" : "RECEIVED"))
	                        .setFontColor(isDelivered ? new DeviceRgb(200,0,0) : new DeviceRgb(0,180,0))
	                        .setFont(bold)
	                        .setTextAlignment(TextAlignment.CENTER));
	                table.addCell(new Cell().add(new Paragraph(item.getName())));

	                // Opening Qty
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(item.getOpeningBalance())).setFont(bold))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Delivered Qty (only for DELIVERED challan)
	                table.addCell(new Cell().add(new Paragraph(isDelivered && item.getDeliveredQty() > 0 
	                        ? String.valueOf(item.getDeliveredQty()) : "-"))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Received Qty (only for RECEIVED challan)
	                table.addCell(new Cell().add(new Paragraph(!isDelivered && item.getReceivedQty() > 0 
	                        ? String.valueOf(item.getReceivedQty()) : "-"))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Closing Balance
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(item.getClosingBalance())).setFont(bold))
	                        .setTextAlignment(TextAlignment.CENTER)
	                        .setBackgroundColor(item.getClosingBalance() >= 0 ? new DeviceRgb(255,255,200) : new DeviceRgb(255,220,220)));
	            }
	        }

	        outer.addCell(new Cell().add(table).setBorder(Border.NO_BORDER));

	        doc.add(outer);
	        doc.close();

	        return baos.toByteArray();
	    }
    
    
	    /**
	     * Generates a PDF statement for a specific customer and item name,
	     * showing only challans/transactions for that item.
	     * Columns: # | Date | Challan No. | Type | Item Name | Opening Qty | Del. Qty | Rec. Qty | Closing Balance
	     */
	    /**
	     * Generates a PDF statement for a specific customer and item name,
	     * showing only challans/transactions for that item.
	     * Columns: # | Date | Challan No. | Type | Item Name | Opening Qty | Del. Qty | Rec. Qty | Closing Balance
	     * - Received Qty shows with '-' sign for RECEIVED challans
	     * - Opening & Closing balances always shown (even if 0)
	     */
	    public byte[] generatePdfForCustomerAndItem(Integer customerId, String itemName) throws Exception {
	        // Fetch customer
	        Customer customer = customerRepository.findById(customerId)
	                .orElseThrow(() -> new CustomException("Customer not found with ID: " + customerId, HttpStatus.NOT_FOUND));

	        // Fetch only challans that contain the specific item
	        List<Challan> challans = challanRepo.findChallansByCustomerAndSpecificItem(customerId, itemName);
	        if (challans.isEmpty()) {
	            throw new CustomException("No challans found for customer ID " + customerId + " with item: " + itemName, HttpStatus.NOT_FOUND);
	        }
	        
	        // Load settings & profile
	        ApplicationSettings settings = appRepo.findById(1).orElse(null);
	        Profile profile = profileRepo.findById(1).orElse(null);

	        ByteArrayOutputStream baos = new ByteArrayOutputStream();
	        PdfWriter writer = new PdfWriter(baos);
	        PdfDocument pdf = new PdfDocument(writer);
	        Document doc = new Document(pdf, PageSize.A4);
	        doc.setMargins(15, 20, 15, 20);

	        PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
	        PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);

	        // Outer container
	        Table outer = new Table(1).useAllAvailableWidth()
	                .setBorder(new SolidBorder(ColorConstants.BLACK, 2))
	                .setMarginBottom(20);

	        // ==================== HEADER ====================
	    	Table headerHelper = new Table(UnitValue.createPercentArray(new float[]{25f, 50f, 25f}))
	    			.useAllAvailableWidth()
	    			.setBorder(Border.NO_BORDER)
	    			.setFixedLayout()
	    			.setHeight(UnitValue.createPointValue(120f)) // ← THIS IS THE KEY: Fixed height!
	    			.setBorderBottom(new SolidBorder(ColorConstants.BLACK, 1f));

	    			// LEFT — LOGO (25%)
	    			Cell leftCell = new Cell()
	    			.setHeight(120f) // Full height
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setTextAlignment(TextAlignment.CENTER)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f)) // Full line
	    			.setPadding(10);

	    			Image logo = safeImage(settings != null ? settings.getLogoBase64() : null, 150, 150);
	    			if (logo != null) {
	    			logo.setAutoScale(true);
	    			logo.setMaxWidth(UnitValue.createPercentValue(92));
	    			leftCell.add(logo);
	    			} else {
	    			leftCell.add(new Paragraph("SNOWCOOL\nTRADING CO.")
	    				.setFont(bold).setFontSize(18)
	    			.setTextAlignment(TextAlignment.CENTER));
	    			}
	    			headerHelper.addCell(leftCell);

	    			// MIDDLE — COMPANY INFO (50%)
	    			Cell middleCell = new Cell()
	    			.setHeight(120f)
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setPaddingLeft(20)
	    			.setPaddingRight(20)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f))
	    			.setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f));
	    			
	    			Paragraph companyInfo = new Paragraph()
	    			.setFont(bold)
	    			.setFontSize(10.5f)
	    			.setMultipliedLeading(1.35f)
	    			.add(new Text("SNOWCOOL TRADING CO.\n").setFontSize(16))
	    			.add(new Text(safe(profile != null ? profile.getAddress() : "-") + "\n"))
	    			.add(new Text("Ph No: " + safe(profile != null ? profile.getMobileNumber() : "-") + "\n"))
	    			.add(new Text("e-mail: " + safe(profile != null ? profile.getEmailId() : "-")))
	    			.setTextAlignment(TextAlignment.LEFT);

	    			middleCell.add(companyInfo);
	    			headerHelper.addCell(middleCell);

	    		// RIGHT — TITLE (25%)
	    			Cell rightCell = new Cell()
	    			.setHeight(120f)
	    			.setVerticalAlignment(VerticalAlignment.MIDDLE)
	    			.setTextAlignment(TextAlignment.CENTER)
	    			.setPadding(15)
	    			.setBorder(Border.NO_BORDER)
	    			.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f));

	    			  Paragraph title = new Paragraph()
	    		                .add(new Text("ORIGINAL FOR RECIPIENT\n").setFont(bold).setFontSize(12))
	    		                .add(new Text("PASSBOOK STATEMENT").setFont(bold).setFontSize(16))
	    		                .setTextAlignment(TextAlignment.CENTER).setMargin(0);
	    		        rightCell.add(title)
	    		                .setBorderLeft(new SolidBorder(1f))
	    		                .setVerticalAlignment(VerticalAlignment.MIDDLE);

	    		     headerHelper.addCell(rightCell);  
	    			// Add to outer
	    			outer.addCell(new Cell()
	    				.add(headerHelper)
	    			.setBorder(Border.NO_BORDER));
	      


	        // ==================== CUSTOMER + ITEM INFO ====================
	        Paragraph custInfo = new Paragraph()
	                .add(new Text("Statement For:\n").setFont(bold).setFontSize(11))
	                .add(new Text(customer.getName() + "\n").setFont(bold).setFontSize(12))
	                .add("Item: " + itemName + "\n")
	                .add("Contact: " + safe(customer.getContactNumber()) + "\n")
	                .add("Address: " + safe(customer.getAddress()) + "\n")
	                .add("Email: " + safe(customer.getEmail()))
	                .setFontSize(10);
	        outer.addCell(new Cell().add(custInfo).setPadding(10).setBorder(Border.NO_BORDER));

	        // ==================== ITEM-SPECIFIC PASSBOOK TABLE ====================
	        Table table = new Table(new float[]{0.6f, 1.8f, 2.2f, 1.8f, 2.8f, 1.8f, 1.8f, 1.8f, 2f})
	                .useAllAvailableWidth()
	                .setMarginTop(15)
	                .setFontSize(9.5f);

	        // Headers
	        String[] headers = {"#", "Date", "Challan No.", "Type", "Item Name", "Opening Qty", "Del. Qty", "Rec. Qty", "Closing Balance"};
	        for (String h : headers) {
	            table.addHeaderCell(new Cell()
	                    .add(new Paragraph(h).setFont(bold))
	                    .setBackgroundColor(ColorConstants.LIGHT_GRAY)
	                    .setTextAlignment(TextAlignment.CENTER)
	                    .setPadding(6));
	        }

	        int srNo = 1;

	        for (Challan ch : challans) {
	            boolean isDelivered = ch.getChallanType() == ChallanType.DELIVERED;

	            // Filter to only include the specific item
	            for (ChallanItem item : ch.getItems()) {
	                if (!item.getName().equalsIgnoreCase(itemName)) {
	                    continue; // Skip non-matching items
	                }

	                table.addCell(new Cell().add(new Paragraph(String.valueOf(srNo++)).setTextAlignment(TextAlignment.CENTER)));
	                table.addCell(new Cell().add(new Paragraph(formatDate(ch.getDate()))));
	                table.addCell(new Cell().add(new Paragraph(ch.getChallanNumber())));
	                table.addCell(new Cell().add(new Paragraph(isDelivered ? "DELIVERED" : "RECEIVED"))
	                        .setFontColor(isDelivered ? new DeviceRgb(200,0,0) : new DeviceRgb(0,180,0))
	                        .setFont(bold)
	                        .setTextAlignment(TextAlignment.CENTER));
	                table.addCell(new Cell().add(new Paragraph(item.getName())));

	                // Opening Qty (always shown, even if 0)
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(item.getOpeningBalance())).setFont(bold))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Delivered Qty — only for DELIVERED challan (positive)
	                table.addCell(new Cell().add(new Paragraph(isDelivered && item.getDeliveredQty() > 0
	                        ? String.valueOf(item.getDeliveredQty()) : "-"))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Received Qty — only for RECEIVED challan (negative with - sign)
	                String recQtyDisplay = "-";
	                if (!isDelivered && item.getReceivedQty() > 0) {
	                    recQtyDisplay = "-" + item.getReceivedQty();
	                }
	                table.addCell(new Cell().add(new Paragraph(recQtyDisplay))
	                        .setTextAlignment(TextAlignment.CENTER));

	                // Closing Balance (always shown, even if 0)
	                table.addCell(new Cell().add(new Paragraph(String.valueOf(item.getClosingBalance())).setFont(bold))
	                        .setTextAlignment(TextAlignment.CENTER)
	                        .setBackgroundColor(item.getClosingBalance() >= 0 ? new DeviceRgb(255,255,200) : new DeviceRgb(255,220,220)));
	            }
	        }

	        outer.addCell(new Cell().add(table).setBorder(Border.NO_BORDER));

	        doc.add(outer);
	        doc.close();

	        return baos.toByteArray();
	    }
	   

    // ====================== HELPER: Load Image from byte[] BLOB ======================
    private Image loadImageFromBlob(byte[] imageBytes, float maxWidth, float maxHeight) {
        if (imageBytes == null || imageBytes.length == 0) {
            log.debug("Image blob is null or empty");
            return null;
        }
        try {
            Image img = new Image(ImageDataFactory.create(imageBytes));
            img.scaleToFit(maxWidth, maxHeight);
            log.debug("Image loaded successfully from BLOB ({} bytes)", imageBytes.length);
            return img;
        } catch (Exception e) {
            log.error("Failed to load image from BLOB ({} bytes)", imageBytes.length, e);
            return null;
        }
    }

    private String nullToDash(Object value) {
        if (value == null) return "-";
        if (value instanceof String s) return s.trim().isEmpty() ? "-" : s;
        if (value instanceof Number n) return n.intValue() == 0 ? "-" : String.valueOf(n);
        return String.valueOf(value);
    }
    
    private String formatSerialNumbers(String[] srNos) {
        return (srNos == null || srNos.length == 0) ? "-" : String.join(" / ", srNos);
    }

    private String formatDate(String dateStr) {
    	if(dateStr == null)
    	{
    		return "-";
    	}
        try { return LocalDate.parse(dateStr).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")); }
        catch (Exception e) { return dateStr; }
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }

    private String formatItemName(String name, String type) {
        if (name == null) return "Unknown";
        String n = name.toLowerCase();
        String t = (type != null ? type : "").toLowerCase();
        boolean isFloron = n.contains("floron");
        boolean isSmall = t.contains("small") || t.contains("14") || t.contains("14kg");
        String size = isSmall ? "Small" : "Big";
        String gas = isFloron ? "Floron" : "Regular";
        return size + " " + gas;
    }

    private static class CylinderTotal {
        final String name;
        int delivered = 0;
        int received = 0;
        CylinderTotal(String name) { this.name = name; }
        CylinderTotal addDelivered(int qty) { this.delivered += qty; return this; }
        CylinderTotal addReceived(int qty) { this.received += qty; return this; }
    }
    
    private static class CylinderTotalExtended {
        final String name;
        int opening = 0;
        int delivered = 0;
        int received = 0;
        int currentBalance = 0;   // renamed for clarity

        CylinderTotalExtended(String name) {
            this.name = name;
        }
    }
    
    private Image safeImage(String base64, float w, float h) {
        if (base64 == null || base64.trim().isEmpty()) return null;
        try {
            String clean = base64.trim();
            if (clean.contains(",")) clean = clean.split(",")[1];
            clean += "=".repeat((4 - clean.length() % 4) % 4);
            byte[] bytes = Base64.getDecoder().decode(clean);
            Image img = new Image(ImageDataFactory.create(bytes));
            img.scaleToFit(w, h);
            return img;
        } catch (Exception e) {
            return null;
        }
    }
}