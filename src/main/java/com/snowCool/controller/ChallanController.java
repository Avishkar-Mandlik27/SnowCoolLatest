package com.snowCool.controller;

import com.snowCool.ExcelGenerator.ChallanExcel;
import com.snowCool.config.JwtUtil;
import com.snowCool.dto.ChallanDTO;
import com.snowCool.dto.ChallanItemDTO;
import com.snowCool.dto.CustomerDTO;
import com.snowCool.dto.DashboardSummaryDTO;
import com.snowCool.dto.PassbookSummaryDTO;
import com.snowCool.exception.CustomException;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.Customer;
import com.snowCool.model.User;
import com.snowCool.pdfgenerator.RecievedChallanPdf;
import com.snowCool.pdfgenerator.StatementPdfGenerator;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.repositories.UserRepository;
import com.snowCool.service.ChallanService;
import com.snowCool.util.AccessControlUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/challans")
public class ChallanController {

    @Autowired private ChallanService challanService;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private UserRepository userRepository;
    @Autowired private RecievedChallanPdf pdfService; // Fixed typo: pdfServcie → pdfService
    @Autowired private StatementPdfGenerator statementPdfGenerator;
    @Autowired private ChallanExcel challanExcel;
    @Autowired private CustomerRepository customerRepository;
    

    // === AUTH HELPERS ===
    private String extractRole(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new CustomException("Missing or invalid Authorization header",HttpStatus.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        try {
            String role = jwtUtil.getRoleFromToken(token);
            return role != null ? role.trim() : null;
        } catch (Exception ex) {
            throw new CustomException("Invalid token",HttpStatus.UNAUTHORIZED);
        }
    }

    private User extractUser(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new CustomException( "Missing or invalid Authorization header",HttpStatus.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        try {
            String username = jwtUtil.getUsernameFromToken(token);
            User user = userRepository.findByUsername(username);
            if (user == null) {
                throw new CustomException("Invalid token user",HttpStatus.UNAUTHORIZED);
            }
            if (user.getActive() != null && !user.getActive()) {
                throw new CustomException("Account disabled",HttpStatus.FORBIDDEN);
            }
            return user;
        } catch (CustomException e) {
            throw e;
        } catch (Exception ex) {
            throw new CustomException("Invalid token",HttpStatus.UNAUTHORIZED);
        }
    }

    private void assertChallanAccess(User user) {
        if (!AccessControlUtil.hasPermission(user, user.getCanManageChallan())) {
            throw new CustomException("Access denied: challan management not permitted",HttpStatus.FORBIDDEN);
        }
    }

    // === CRUD ENDPOINTS ===
    @PostMapping("/create")
    public ChallanDTO createChallan(@Valid @RequestBody ChallanDTO challanDTO,
                                    @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        System.out.println("Creating challan by user: {} "+ user.getUsername());
        return challanService.createSingleTypeChallan(challanDTO,user.getUsername());
    }

    @GetMapping("/getByChallanId/{id}")
    public ChallanDTO getChallanById(@PathVariable int id,
                                     @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        return challanService.getChallanById(id);
    }

    @GetMapping("/getAllChallan")
    public List<ChallanDTO> getAllChallans(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        return challanService.getAllChallans();
    }

    @PutMapping("/updateChallanById/{id}")
    public ResponseEntity<ChallanDTO> updateChallan(@PathVariable int id,
                                                @Valid @RequestBody ChallanDTO challanDTO,
                                                @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        System.out.println("Updating challan {} by user: {} "+ id + user.getUsername());
        return challanService.updateChallan(id, challanDTO,user.getUsername());
    }

    @DeleteMapping("/deleteChallanById/{id}")
    public ResponseEntity<Void> deleteChallan(@PathVariable int id,
                                              @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        challanService.deleteChallan(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/deleteMultipleChallans")
    public ResponseEntity<String> deleteMultipleChallans(@RequestBody List<Integer> ids,
                                                         @RequestHeader(value = "Authorization", required = false) String authHeader) {
        System.out.println("Api Called-");
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return challanService.deleteMultipleChallans(ids);
    }

    // === PDF DOWNLOAD ===
    @GetMapping(value = "/download/{challanId}", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<ByteArrayResource> download(@PathVariable int challanId,
                                                      @RequestHeader(value = "Authorization", required = false) String authHeader) {
        try {
            User user = extractUser(authHeader);
            assertChallanAccess(user);

            byte[] pdfBytes = pdfService.generatePdfBytes(challanId);
            String fileName = "Challan_" + challanId + ".pdf";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(ContentDisposition.attachment().filename(fileName).build());

            System.out.println("PDF generated for challan {} by user: {}"+ challanId + user.getUsername());

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(new ByteArrayResource(pdfBytes));

        } catch (Exception e) {
        	System.out.println("PDF generation failed for challan {}" + challanId +e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }
    
    @GetMapping("/download/excel/{challanId}")
    public ResponseEntity<byte[]> downloadChallanExcel(@PathVariable int challanId , @RequestHeader(value = "Authorization", required = false) String authHeader) throws Exception {
        
    	User user = extractUser(authHeader);  	
    	assertChallanAccess(user);
    	
    	byte[] excelBytes = challanExcel.generateExcelForSingleChallan(challanId);

        String fileName = "Challan_" + challanId + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Challan_" + challanId + ".xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excelBytes);
    }
    
    
    @GetMapping("/getCustomersChallanNumbers/{id}")
    public List<String> getChallanByCustomerId(@PathVariable int id, @RequestHeader(value = "Authorization", required = false) String authHeader)
    {
    	User user = extractUser(authHeader);  	
    	assertChallanAccess(user);
    	return challanService.getChallanByCustomerId(id);
    }
    
    @GetMapping("/getCustomersChallan/{challanNumber}")
    public ChallanDTO getChallanByChallanNumber(@PathVariable String challanNumber,@RequestHeader(value = "Authorization", required = false) String authHeader)
    {
    	String safeChallanNumber = challanNumber.replace("_", "/");
    	User user = extractUser(authHeader);
    	assertChallanAccess(user);
    	return challanService.getChallanByChallanNumber(safeChallanNumber);
    }
    
    @GetMapping("/searchChallans")
    public Page<ChallanDTO> searchChallans(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String contactNumber,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String challanType,
            @RequestParam(required = false) String fromDate,  // YYYY-MM-DD
            @RequestParam(required = false) String toDate,    // YYYY-MM-DD
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestHeader("Authorization") String authHeader) {

        User user = extractUser(authHeader);
        assertChallanAccess(user);

        Page<ChallanDTO> result = challanService.searchChallans(
            name, contactNumber, email, challanType, fromDate, toDate, page, size);

        return result;
    }

//    @PostMapping("/download/bulk")
//    public ResponseEntity<byte[]> downloadBulk(@RequestBody int[] ids) throws Exception {
//        byte[] pdf = pdfService.generateMultipleChallansPdf(ids);
//        return ResponseEntity.ok()
//                .contentType(MediaType.APPLICATION_PDF)
//                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Multiple_Challans_" + LocalDate.now() + ".pdf")
//                .body(pdf);
//    }
    
    @GetMapping("/page")
    public Page<ChallanDTO> getChallansPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,           // Match your Flutter batchSize
            @RequestParam(required = false) Integer customerId,     // Required for passbook
            @RequestParam(required = false) String search,           // Search by name/mobile/challan
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {

        User user = extractUser(authHeader);
        assertChallanAccess(user);

        return challanService.getChallansPage(
            PageRequest.of(page, size)
        );
    }
    
    @GetMapping("/getDashboardData")
    public DashboardSummaryDTO getDashboardData()
    {
    	DashboardSummaryDTO dashboardSummaryDTO = challanService.getProductDashBoardSummary();
    	
    	if(dashboardSummaryDTO != null)
    	{
    		return dashboardSummaryDTO;
    	}
    	else
    	{
    		throw new CustomException("Falied To Fetch DashBoard Details", HttpStatus.BAD_REQUEST);
    	}	
    }
    
    
    
    @GetMapping("/getPassbook")
    public Page<ChallanDTO> getPassbook(@RequestHeader(value = "Authorization", required = false) String authHeader,
    									@RequestParam(defaultValue = "0") int page,
    									@RequestParam(defaultValue = "10") int size) 
    {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        Page<ChallanDTO> result = challanService.getPassbook(page, size);
        return result;
    }
    
    @GetMapping("/searchPassbook")
    public Page<ChallanDTO> searchPassbook(
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String contactNumber,
        @RequestParam(required = false) String srNo,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);

        Page<ChallanDTO> result = challanService.searchPassbook(name, contactNumber, srNo, page, size);

        return result;
    }
    
    @GetMapping("/search/PoOrSite")
    public ResponseEntity<Page<ChallanDTO>> search(
        @RequestParam(required = false) String po,
        @RequestParam(required = false) String site,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestHeader(value = "Authorization", required = false) String authHeader
        ) 
    {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        return ResponseEntity.ok(challanService.searchByPoOrSite(po, site, page, size));
    }
    
    @GetMapping("/count/delivered")
    public ResponseEntity<Long> getDeliveredCount(@RequestHeader(value = "Authorization", required = false) String authHeader) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        long count = challanService.getDeliveredChallanCount();
        return ResponseEntity.ok(count);
    }
    
    @GetMapping("/delivered/date")
    public Page<ChallanDTO> getDeliveredChallansByDateRange(
//        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
//        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
    		@RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        return challanService.getDeliveredChallanByDate(fromDate, toDate, page, size);
    }
    
    @GetMapping("/getReceivedChallans")
    public Page<ChallanDTO> getReceivedChallans(@RequestHeader(value = "Authorization", required = false) String authHeader,
    									@RequestParam(defaultValue = "0") int page,
    									@RequestParam(defaultValue = "10") int size
    									) 
    {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        Page<ChallanDTO> result = challanService.getReceivedChallans(page, size);
        return result;
    }
    
    @GetMapping("/statement/pdf")
    public ResponseEntity<byte[]> getCustomerStatementPdf(
    		@RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam int customerId) throws Exception {

//        LocalDate fromDate = LocalDate.parse(from, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
//        LocalDate toDate = LocalDate.parse(to, DateTimeFormatter.ofPattern("yyyy-MM-dd"));

    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        byte[] pdf = challanService.getCustomerStatementPdf(customerId);

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=statement_" + customerId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
    
    @PostMapping("/statementMultiple/pdf")
    public ResponseEntity<byte[]> getMultipleChallanStatementPdf(
    		@RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody List<ChallanDTO> deliveredChallans) throws Exception {

//        LocalDate fromDate = LocalDate.parse(from, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
//        LocalDate toDate = LocalDate.parse(to, DateTimeFormatter.ofPattern("yyyy-MM-dd"));

    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        byte[] pdf = challanService.generateStatementPdfForMultipleChallans(deliveredChallans);

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=statement.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
    
    @GetMapping("/getChallansByCustomerId")
    public Page<ChallanDTO> getChallansByCustomerId(@RequestHeader(value = "Authorization", required = false) String authHeader,
    		@RequestParam int customerId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size
			) 
    {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        Page<ChallanDTO> result = challanService.getChallansByCustomerId(customerId,page, size);
        return result;
    }
    
    @GetMapping("/date")
    public Page<ChallanDTO> getChallansByDateRange(
//        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
//        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
    		@RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size,
        @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        return challanService.getDeliveredChallanByDate(fromDate, toDate, page, size);
    }
    
    
 // ChallanController.java or PassbookController.java

    @GetMapping("/passbook")
    public ResponseEntity<Page<ChallanDTO>> getPassbook(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String contactNumber,
            @RequestParam(required = false) String srNo,
            @RequestParam(required = false) String poNumber,
            @RequestParam(required = false) String siteLocation,
            @RequestParam(required = false) String itemName,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestHeader("Authorization") String authHeader) {
    	
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        
        System.out.println(srNo);

        Pageable pageable = PageRequest.of(page, size);

        Page<ChallanDTO> result = challanService.searchDeliveredPassbook(
            name,
            contactNumber,
            srNo,
            poNumber,
            siteLocation,
            fromDate,
            toDate,
            itemName,
            pageable
        );

        return ResponseEntity.ok(result);
    }
    
    
    @DeleteMapping("/deleteReceived/{id}")
    public ResponseEntity<String> deleteReceivedChallan(@PathVariable Integer id,  @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        challanService.deleteReceivedChallan(id);
        return ResponseEntity.ok("Received challan deleted and parent updated");
    }
    
    
    @DeleteMapping("/deleteDelivered/{id}")
    public ResponseEntity<String> deleteDeliveredChallan(@PathVariable int id ,  @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        challanService.deleteDeliveredChallanWithAllReturns(id);
        return ResponseEntity.ok("Delivered challan and all its returns deleted successfully");
    }
    
    @GetMapping("/getDeliveredChallansExcel")
    public ResponseEntity<byte[]> getDeliveredChallansExcel(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) throws Exception {

        User user = extractUser(authHeader);
        assertChallanAccess(user);

        List<ChallanDTO> deliveredList = challanService.getAllDeliveredChallans(fromDate, toDate);
        byte[] data = challanService.generateDeliveredChallansExcel(deliveredList);
        
        if(data == null)
        {
        	throw new CustomException("Failed to Generate Excel", HttpStatus.NOT_FOUND);
        }

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=All_Challans_Statement.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(data);
    }
    
    @GetMapping("/getAllDeliveredChallansStatement")
    public ResponseEntity<byte[]> getAllDeliveredChallanStatementPdf(
    		@RequestHeader(value = "Authorization", required = false) String authHeader , @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate) throws Exception {

//        LocalDate fromDate = LocalDate.parse(from, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
//        LocalDate toDate = LocalDate.parse(to, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    	
    	List<ChallanDTO> deliveredChallans = challanService.getAllDeliveredChallans(fromDate, toDate);

    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        byte[] pdf = challanService.generateStatementPdfForMultipleChallans(deliveredChallans);

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=statement.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
    
    @GetMapping("/getSingleChallanStatement/pdf")
    public ResponseEntity<byte[]> getSingleDeliveredChallanStatementPdf(
    		@RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam String challanNumber) throws Exception {

//        LocalDate fromDate = LocalDate.parse(from, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
//        LocalDate toDate = LocalDate.parse(to, DateTimeFormatter.ofPattern("yyyy-MM-dd"));

    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
        byte[] pdf = challanService.generateStatementPdfForSingleChallans(challanNumber);

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=statement_" + challanNumber + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
    
    
    @GetMapping("/getCustomersInventoryItems/{id}")
    public List<ChallanItemDTO> getCustomersInventoryItems(@RequestHeader(value = "Authorization", required = false) String authHeader,@PathVariable int id)
    {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    
        return challanService.getCustomersInventoryItems(id);
    }
    
    @GetMapping("/getPassbookSummary")
    public List<PassbookSummaryDTO> getPassbookSummary(@RequestHeader(value = "Authorization", required = false) String authHeader ,  @RequestParam(required = false) int id,@RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate)
	{
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
		return challanService.getCustomersPassbookSummary(id, fromDate, toDate);
	}
    
    @GetMapping("/pdf/item")
    public ResponseEntity<byte[]> getItemPdf(@RequestParam Integer customerId, @RequestParam String itemName ,@RequestHeader(value = "Authorization", required = false) String authHeader ) throws Exception {
        
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
    	
    	byte[] pdfBytes = statementPdfGenerator.generatePdfForCustomerAndItem(customerId, itemName);
    	
    	String newItemName = itemName.trim().replace(" ", "_");
    	
    	Customer customer = customerRepository.findById(customerId).orElse(null);
    	
 	
    	if(customer == null)
    	{
    		throw new CustomException("Customer Not Found", HttpStatus.NOT_FOUND);
    	}
    	
    	String customerName = customer.getName();
    	
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + customerName + "_"+newItemName+ "_Passbook.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
    
    @GetMapping("/excel/item")
    public ResponseEntity<byte[]> getItemExcel(
    		@RequestParam Integer customerId, @RequestParam String itemName ,@RequestHeader(value = "Authorization", required = false) String authHeader ) throws Exception {

        User user = extractUser(authHeader);
        assertChallanAccess(user);
        
        System.out.println(customerId);
        System.out.println(itemName);
        
        Customer customer = customerRepository.findById(customerId).orElse(null);
    	
     	
    	if(customer == null)
    	{
    		throw new CustomException("Customer Not Found", HttpStatus.NOT_FOUND);
    	}

        byte[] data = challanService.generateExcelForCustomerAndItem(customerId,itemName);

        if(data == null)
        {
        	throw new CustomException("Falied to Generate Excel", HttpStatus.NOT_FOUND);
        }
        
        String newItemName = itemName.trim().replace(" ", "_");
        String customerName = customer.getName().trim().replace(" ", "_");
        
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=" + customerName + "_"+newItemName+ "_Passbook.xlsx")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(data);
    }
    
//    @GetMapping("/getPreviousBalance/{customerId}")
//    public Double findPreviousDouble(@PathVariable Integer customerId,@RequestHeader(value = "Authorization", required = false) String authHeader )
//    {
//    	User user = extractUser(authHeader);
//        assertChallanAccess(user);
//    	return challanService.findPreviousNewDeposite(customerId);
//    }
}
    
