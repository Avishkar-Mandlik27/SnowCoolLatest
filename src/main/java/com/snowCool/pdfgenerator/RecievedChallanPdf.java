package com.snowCool.pdfgenerator;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.draw.SolidLine;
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
import java.util.Base64;

@Service
public class RecievedChallanPdf {

    private static final Logger log = LoggerFactory.getLogger(RecievedChallanPdf.class);

    @Autowired private ApplicationSettingsRepository appRepo;
    @Autowired private ChallanRepository challanRepo;
    @Autowired private ProfileRepository profileRepo;

    public byte[] generatePdfBytes(int challanId) throws Exception {
        Challan challan = challanRepo.findByIdWithItems(challanId)
                .orElseThrow(() -> new RuntimeException("Challan not found: " + challanId));

        Customer customer = challan.getCustomer();
        if (customer == null) throw new CustomException("Customer not found", HttpStatus.NOT_FOUND);

        ApplicationSettings settings = appRepo.findById(1).orElse(null);
        Profile profile = profileRepo.findById(1).orElse(null);

        return createSingleChallanPdf(customer, challan, settings, profile);
    }

   private byte[] createSingleChallanPdf(Customer customer, Challan challan,
            ApplicationSettings settings, Profile profile) throws Exception {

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
// ====================== HEADER – FULL-HEIGHT VERTICAL LINES (PERFECT) ======================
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
	.setPadding(5)
	.setBorder(Border.NO_BORDER)
	.setBorderLeft(new SolidBorder(ColorConstants.BLACK, 1f));

	Paragraph title = new Paragraph()
	.add(new Text("ORIGINAL FOR RECIPIENT\n").setFont(bold).setFontSize(9f))
	.add(new Text("DELIVERY CHALLAN\n").setFont(bold).setFontSize(12f))
	.add(new Text(challan.getChallanType() != null ? "("+challan.getChallanType().name()+")" : "N/A")
		.setFont(font).setFontSize(12f));

	rightCell.add(title);
	headerHelper.addCell(rightCell);

	// Add to outer
	outer.addCell(new Cell()
		.add(headerHelper)
	.setBorder(Border.NO_BORDER));

	 Table infoHelper = new Table(UnitValue.createPercentArray(new float[]{50f, 50f}))
             .useAllAvailableWidth()
             .setBorder(Border.NO_BORDER)
             .setFixedLayout();


     // LEFT — TRANSPORT + Customer (TABLE Approach)
     Table leftTransportTable = new Table(1).useAllAvailableWidth().setBorder(Border.NO_BORDER);

//Transport Details Cell
     Cell transportCell = new Cell()
             .setBorder(Border.NO_BORDER)
             .setPadding(8);

     Paragraph transportPara = new Paragraph()
             .add(new Text("Transport Detail:\n").setFont(bold).setFontSize(12))
             .add(new Text("Transport     : ").setFont(font).setFontSize(10f))
             .add(new Text(safe(challan.getTransporter()) + "\n").setFont(bold).setFontSize(10))
             .add(new Text("Driver Name   : ").setFont(font).setFontSize(10f))
             .add(new Text(safe(challan.getDriverName()) + " - " + safe(challan.getDriverNumber()) + "\n").setFont(bold).setFontSize(10f))
             .add(new Text("Vehicle No    : ").setFont(font).setFontSize(10f))
             .add(new Text(safe(challan.getVehicleNumber())).setFont(bold).setFontSize(10f));

     transportCell.add(transportPara);
     leftTransportTable.addCell(transportCell);

     // Horizontal line AFTER Transport Details
     Cell lineCell = new Cell()
             .setBorder(Border.NO_BORDER)
             .setPadding(0);

     lineCell.add(
             new LineSeparator(new SolidLine(1f))
                     .setWidth(UnitValue.createPercentValue(100))
                     .setMarginTop(2)
                     .setMarginBottom(0)   // ✅ IMPORTANT
     );

     leftTransportTable.addCell(lineCell);


//Customer Info below transport
     Paragraph heading = new Paragraph()
             .add(new Text("DELIVERY CHALLAN FOR").setFont(bold).setFontSize(11))
             .setMarginTop(0).setMarginBottom(2);

     Paragraph customerName = new Paragraph(safe(customer.getName()))
             .setFont(bold).setFontSize(10).setMarginTop(0).setMarginBottom(2);

     Paragraph customerDetails = new Paragraph()
             .setFont(font).setFontSize(9.5f)
             .add(new Text("Ph No      : ").setFont(font))
             .add(new Text(safe(customer.getContactNumber()) + "\n").setFont(bold))
             .add(new Text("Email      : ").setFont(font))
             .add(new Text(safe(customer.getEmail()) + "\n").setFont(bold))
             .add(new Text("Address    : ").setFont(font))
             .add(new Text(safe(customer.getAddress()) + "\n").setFont(bold));

     Cell customerCell = new Cell().setBorder(Border.NO_BORDER).setPadding(8);
     customerCell.add(heading).add(customerName).add(customerDetails);
     leftTransportTable.addCell(customerCell);

//Add leftTransportTable to infoHelper
     infoHelper.addCell(new Cell()
             .add(leftTransportTable)
             .setBorder(Border.NO_BORDER)
             .setBorderRight(new SolidBorder(ColorConstants.BLACK, 1f))
             .setPadding(0));


     // RIGHT — Challan Info
     Table rightChallanTable = new Table(1).useAllAvailableWidth().setBorder(Border.NO_BORDER);

//Challan No + Date
     Cell challanNoCell = new Cell().setBorder(Border.NO_BORDER).setPadding(4);
     challanNoCell.add(new Paragraph()
             .setFontSize(10)
             .add(new Text("Challan No : ").setFont(bold)).setFontSize(10).setVerticalAlignment(VerticalAlignment.MIDDLE)
             .add(new Text(safe(challan.getChallanNumber())).setFont(bold).setFontColor(ColorConstants.BLUE)).setPadding(8)
             .add(new Text("     Date : ").setFont(bold)).setFontSize(10)
             .add(new Text(formatDate(challan.getDate())))
     );
     rightChallanTable.addCell(challanNoCell);

//Horizontal line
     // Horizontal line AFTER Challan No & Date
     Cell challanNoLineCell = new Cell()
             .setBorder(Border.NO_BORDER)
             .setPadding(0);


     challanNoLineCell.add(
             new LineSeparator(new SolidLine(1f))
                     .setWidth(UnitValue.createPercentValue(100))
                     .setMarginTop(2)
                     .setMarginBottom(0)
     );

     rightChallanTable.addCell(challanNoLineCell);


//Challan Type
     Cell challanTypeCell = new Cell().setBorder(Border.NO_BORDER);
     challanTypeCell.add(new Paragraph()
             .setFontSize(9.5f)
             .add(new Text("Challan Type : ").setFont(bold)).setFontSize(10)
             .add(new Text(challan.getChallanType() != null ? challan.getChallanType().name() : "N/A").setFont(bold).setFontSize(10)).setPadding(9).setVerticalAlignment(VerticalAlignment.MIDDLE)
     );
     rightChallanTable.addCell(challanTypeCell);

//Horizontal line after Challan Type

     Cell challanTypeLine = new Cell()
             .setBorder(Border.NO_BORDER)
             .setMarginTop(0)
             .setMarginBottom(0);

     challanTypeLine.add(
             new LineSeparator(new SolidLine(1f))
                     .setWidth(UnitValue.createPercentValue(100))
                     .setMarginTop(0)
                     .setMarginBottom(0)   // 🔑 important
     );

     rightChallanTable.addCell(challanTypeLine);


//Delivery Info
     Cell deliveryCell = new Cell().setBorder(Border.NO_BORDER).setPadding(9);
     Paragraph deliveryInfo = new Paragraph().setFontSize(10)
            // .add(new Text("Delivery Address : ").setBold()).add(new Text(safe(customer.getAddress()) + "\n"))
             //.add(new Text("Site Location : ").setBold()).add(new Text(safe(challan.getSiteLocation()) + "\n"))
           //  .add(new Text("Delivery Details : ").setBold()).add(new Text(safe(challan.getDeliveryDetails()) + "\n"));
             .add(new Text("Site Location : ").setFont(bold).setFontSize(10))       // label bold + size 10
             .add(new Text(safe(challan.getSiteLocation())).setFont(font).setFontSize(10)) // value size 10
             .add(new Text("\n")) // new line
             .add(new Text("Delivery Details : ").setFont(bold).setFontSize(10))  // label bold + size 10
             .add(new Text(safe(challan.getDeliveryDetails())).setFont(font).setFontSize(10)) // value size 10
             .add(new Text("\n"));
     deliveryCell.add(deliveryInfo);
     rightChallanTable.addCell(deliveryCell);

//Add rightChallanTable to infoHelper
     infoHelper.addCell(new Cell()
             .add(rightChallanTable)
             .setBorder(Border.NO_BORDER)
             .setPadding(0));

     infoHelper.setBorderBottom(new SolidBorder(ColorConstants.BLACK, 1f));
    outer.addCell(new Cell().add(infoHelper).setBorder(Border.NO_BORDER));

	// ====================== ITEMS TABLE ======================
	Table items = new Table(new float[]{0.5f, 2.5f, 1.2f, 2.3f, 1f, 0.8f})
	.useAllAvailableWidth().setMarginTop(-1);

	String[] headers = {"#", "Cylinder Name", "Type", "Product Sr.No", 
		challan.getChallanType() == ChallanType.DELIVERED ? "Del. Qty" : "Rec. Qty", "Unit"};
	for (String h : headers) {
	items.addHeaderCell(new Cell()
		.add(new Paragraph(h).setFont(bold).setFontSize(9))
	.setBackgroundColor(ColorConstants.LIGHT_GRAY)
	.setTextAlignment(TextAlignment.CENTER)
	.setPadding(6));
	}

	java.util.List<ChallanItem> itemList = challan.getItems();
	int sr = 1, totalQty = 0;

	if (itemList != null && !itemList.isEmpty()) {
	for (ChallanItem it : itemList) {
	if (challan.getChallanType() == ChallanType.DELIVERED) {
	totalQty += it.getDeliveredQty();
	} else {
		totalQty += it.getReceivedQty();
	}
		items.addCell(new Cell().add(new Paragraph(String.valueOf(sr++)).setTextAlignment(TextAlignment.CENTER)).setFontSize(8.5f));
		items.addCell(new Cell().add(new Paragraph(safe(it.getName()))).setFontSize(8.5f));
		items.addCell(new Cell().add(new Paragraph(safe(it.getType()))).setTextAlignment(TextAlignment.CENTER).setFontSize(8.5f));
		items.addCell(new Cell().add(new Paragraph(formatSerialNumbers(it.getSrNo()))).setFontSize(8));
		items.addCell(new Cell().add(new Paragraph(challan.getChallanType() == ChallanType.DELIVERED ? String.valueOf(it.getDeliveredQty()) : String.valueOf(it.getReceivedQty()) ).setTextAlignment(TextAlignment.CENTER)).setFontSize(8.5f));
		items.addCell(new Cell().add(new Paragraph("Nos")).setTextAlignment(TextAlignment.CENTER).setFontSize(8.5f));
	}
	} else {
		items.addCell(new Cell(1, 6).add(new Paragraph("No items found").setFont(font).setFontSize(9))
		.setTextAlignment(TextAlignment.CENTER).setPadding(10));
	}

	// Total Row
	items.addCell(new Cell(1, 4).add(new Paragraph("Total Quantity").setFont(bold).setFontSize(10))
		.setTextAlignment(TextAlignment.RIGHT).setPadding(8));
	items.addCell(new Cell().add(new Paragraph(String.valueOf(totalQty)).setFont(bold).setFontSize(10))
		.setTextAlignment(TextAlignment.CENTER).setPadding(8));
	items.addCell(new Cell());

	outer.addCell(new Cell().add(items).setBorder(Border.NO_BORDER));

	// ====================== TERMS & CONDITIONS + SIGNATURES ======================
	Div finalBlock = new Div().setKeepTogether(true);

	Table bottom = new Table(UnitValue.createPercentArray(new float[]{62f, 38f}))
	.useAllAvailableWidth();
	
    // ----------------- Deposit Info -----------------

    // Safely get deposit and narration values from Challan
    String deposit = challan != null ? String.valueOf(challan.getReturnedAmount().getLast()) : "-";
    String depositNarration = challan != null && challan.getDepositeNarration() != null
            ? challan.getDepositeNarration().trim()
            : "-";

    // Deposit Info Paragraph
    Paragraph depositPara = new Paragraph()
            .setFontSize(9.5f)
            .setMarginBottom(6) // small space before Terms
            .add(new Text("Deposit: ").setFont(bold)).setFontSize(10)
          //  .add(new Text(deposit + "\n"))             // deposit amount
            .add(new Text(deposit).setFont(bold).setFontSize(9.5f)) // ✅ deposit value bold
            .add(new Text("\n"))                                     // new line

            .add(new Text("Narration: ").setFont(bold)).setFontSize(10)
            .add(new Text(depositNarration + "\n"));   // deposit narration

    // Deposit info on top
    Cell termsCell = new Cell().setPadding(12).setBorder(new SolidBorder(ColorConstants.BLACK, 0.8f));
    termsCell.add(depositPara);

//Add a normal black horizontal line to separate Deposit from Terms
    Div separatorLine = new Div()
            .setHeight(1f)                       // thickness
            .setBackgroundColor(ColorConstants.BLACK)
            .setMarginTop(4)                     // space above the line
            .setMarginBottom(4)
            .setMarginLeft(-12)                  // negate cell padding on left
            .setMarginRight(-12);     // space below the line

    termsCell.add(separatorLine);  // add the line

//Now add Terms & Conditions below the line


    // Terms

    termsCell.add(new Paragraph("GAS CYLINDER RULES 2004 & TERMS:").setFont(bold).setFontSize(10).setMarginBottom(10));

    String terms = settings != null && settings.getTermsAndConditions() != null
            ? settings.getTermsAndConditions().trim()
            : "• Do Not Change the colour of this cylinder.\n" +
            "• This Cylinder should be filled with any gas other than the one it now contains.\n" +
            "• No flammable material should be stored in the immediate vicinity of this cylinder.\n" +
            "• No oil or similar lubricant should be used on the valves or other fittings.\n" +
            "• The cylinder is the property of M/s SnowCool Trading Co. and is loaned to the customer.\n" +
            "• Lost cylinder: ₹8000 + GST will be charged.\n" +
            "• Valve/Key damage: ₹750 + GST each\n" +
            "• Refilling/treatment charges extra";

	Paragraph termsPara = new Paragraph()
	.setFontSize(8f)
	.setMultipliedLeading(1.4f)
	.setMargin(0);

	String[] lines = terms.split("\r?\n");
	for (String line : lines) {
		String trimmed = line.trim();
		if (trimmed.isEmpty()) {
		termsPara.add("\n");
		continue;
	}
			boolean isBullet = trimmed.startsWith("•") ||
 				trimmed.startsWith("-") ||
 				trimmed.startsWith("*") ||
 				trimmed.matches("^\\d+\\.") ||
 				trimmed.matches("^\\d+\\)");
	Text text = new Text(trimmed + "\n")
	.setFont(isBullet ? bold : font)
	.setFontSize(8f);
	termsPara.add(text);
	}

	termsCell.add(termsPara);
	bottom.addCell(termsCell);

	// Right: Signatures – Customer on top, Authorised below
	Cell signCell = new Cell()
	.setTextAlignment(TextAlignment.CENTER)
	.setPaddingTop(20)
	.setPaddingBottom(20);

	// === CUSTOMER SIGNATURE (NEW – ON TOP) ===
	signCell.add(new Paragraph("Customer Signature")
		.setFont(bold)
	.setFontSize(10)
	.setMarginBottom(5));

	signCell.add(new Paragraph("Name: " + safe(customer.getName()))
		.setFont(font)
	.setFontSize(9));

	signCell.add(new Paragraph("Contact: " + safe(customer.getContactNumber()))
    .setFont(font)
	.setFontSize(9)
	.setMarginBottom(15));

	// Blank space for customer signature (large enough for physical signing)
	signCell.add(new Paragraph("\n\n") // ~7 empty lines for generous space
		.setFontSize(10));

	// Horizontal separator between signatures
	signCell.add(new Paragraph()
		.add(new LineSeparator(new SolidLine(1f))
		.setWidth(UnitValue.createPercentValue(100)))
	.setMarginTop(15)
	.setMarginBottom(10));

	// === AUTHORISED SIGNATORY ===
	signCell.add(new Paragraph("For SnowCool Trading Co.")
		.setFont(bold)
	.setFontSize(10));
	
	signCell.add(new Paragraph("Authorised Signatory")
		.setFont(bold)
	.setFontSize(10));

	Image signature = safeImage(settings != null ? settings.getSignatureBase64() : null, 140, 70);
	if (signature != null) {
	    signature.setHorizontalAlignment(HorizontalAlignment.CENTER);   // ← This is the key line!
	    signature.setMarginTop(10);
	    signCell.add(signature);
	}

	bottom.addCell(signCell);

	finalBlock.add(bottom);

	// Footer
	Paragraph footer = new Paragraph()
	.setFontSize(9)
	.add(new Text("Ph: ").setFont(bold))
	.add(new Text(safe(profile != null ? profile.getMobileNumber() : "-")))
	.add(new Tab())
	.addTabStops(new TabStop(1000, TabAlignment.RIGHT))
	.add(new Text("You may write to us with your feedback at ").setFont(bold))
	.add(new Text(safe(profile != null ? profile.getEmailId() : "-")));
	finalBlock.add(new Cell().add(footer)
		.setBorderTop(new SolidBorder(1f))
	.setPaddingTop(8).setPaddingBottom(8));

	outer.addCell(new Cell().add(finalBlock).setBorder(Border.NO_BORDER));

	doc.add(outer);
	doc.close();

	return baos.toByteArray();
}
   

    // ====================== HELPERS ======================
    private String formatSerialNumbers(String[] srNos) {
        if (srNos == null || srNos.length == 0) return "-";
        return String.join(" / ", srNos);
    }

    private String formatDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "-";
        try {
            return LocalDate.parse(dateStr).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "-" : s.trim();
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