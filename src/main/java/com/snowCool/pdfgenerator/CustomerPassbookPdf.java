package com.snowCool.pdfgenerator;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;

import com.snowCool.model.Customer;
import com.snowCool.model.Challan;
import com.snowCool.model.CylinderTransaction;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.repositories.CylinderTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class CustomerPassbookPdf {

    @Autowired private CustomerRepository customerRepo;
    @Autowired private CylinderTransactionRepository txRepo;

    public byte[] generate(int customerId) throws Exception {
        Customer customer = customerRepo.findById(customerId).orElse(null);
        if (customer == null) throw new IllegalArgumentException("Customer not found: " + customerId);
        List<CylinderTransaction> txs = txRepo.findByCustomer_IdOrderByTransactionDateDesc(customerId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdf = new PdfDocument(writer);
        Document doc = new Document(pdf, PageSize.A4);
        doc.setMargins(20, 20, 20, 20);

        PdfFont font = PdfFontFactory.createFont(StandardFonts.HELVETICA);
        PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);

        doc.add(new Paragraph("Customer Transactions Passbook").setFont(bold).setFontSize(16).setTextAlignment(TextAlignment.CENTER));
        doc.add(new Paragraph("Customer: " + customer.getName()).setFont(font).setFontSize(11));
        doc.add(new Paragraph("Contact: " + (customer.getContactNumber() != null ? customer.getContactNumber() : "") + "    Email: " + (customer.getEmail() != null ? customer.getEmail() : "")).setFont(font).setFontSize(10));
        doc.add(new Paragraph("Address: " + (customer.getAddress() != null ? customer.getAddress() : "")).setFont(font).setFontSize(10));
        doc.add(new Paragraph(" "));

        Table table = new Table(UnitValue.createPercentArray(new float[]{18, 22, 22, 14, 12, 12})).useAllAvailableWidth();
        table.addHeaderCell(new Cell().add(new Paragraph("Date").setFont(bold)).setTextAlignment(TextAlignment.CENTER));
        table.addHeaderCell(new Cell().add(new Paragraph("Challan No").setFont(bold)).setTextAlignment(TextAlignment.CENTER));
        table.addHeaderCell(new Cell().add(new Paragraph("Item").setFont(bold)).setTextAlignment(TextAlignment.CENTER));
        table.addHeaderCell(new Cell().add(new Paragraph("Type").setFont(bold)).setTextAlignment(TextAlignment.CENTER));
        table.addHeaderCell(new Cell().add(new Paragraph("Qty").setFont(bold)).setTextAlignment(TextAlignment.CENTER));
        table.addHeaderCell(new Cell().add(new Paragraph("Unit").setFont(bold)).setTextAlignment(TextAlignment.CENTER));

        DateTimeFormatter df = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (CylinderTransaction tx : txs) {
            String date = tx.getTransactionDate() != null ? df.format(tx.getTransactionDate()) : "";
            String challanNo = tx.getChallan() != null ? tx.getChallan().getChallanNumber() : "-";
            table.addCell(new Cell().add(new Paragraph(date)).setTextAlignment(TextAlignment.CENTER));
            table.addCell(new Cell().add(new Paragraph(challanNo)));
            table.addCell(new Cell().add(new Paragraph(tx.getItemName() != null ? tx.getItemName() : "")));
            table.addCell(new Cell().add(new Paragraph(tx.getTransactionType() != null ? tx.getTransactionType().name() : "")));
            table.addCell(new Cell().add(new Paragraph(String.valueOf(tx.getQuantity()))).setTextAlignment(TextAlignment.RIGHT));
            table.addCell(new Cell().add(new Paragraph(tx.getUnit() != null ? tx.getUnit() : "NOS")).setTextAlignment(TextAlignment.CENTER));
        }

        doc.add(table);
        doc.close();
        return baos.toByteArray();
    }
}

