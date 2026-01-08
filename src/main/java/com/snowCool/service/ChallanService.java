package com.snowCool.service;

import com.snowCool.dto.ChallanDTO;
import com.snowCool.dto.ChallanItemDTO;
import com.snowCool.dto.DashboardSummaryDTO;
import com.snowCool.dto.PassbookSummaryDTO;
import com.snowCool.dto.ProductSalesSummary;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.Customer;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

public interface ChallanService {
	void createInitialChallansAsync(ChallanDTO challanDto, String userName,Customer customer);
	public List<ChallanDTO> createChallan(ChallanDTO dto, String userName,Customer customer);
	
	byte[] generateDeliveredChallansExcel(List<ChallanDTO> deliveredList) throws Exception;
	
	byte[] generateExcelForCustomerAndItem (Integer customerId, String itemName) throws Exception;
	
	public void recomputeAllChallansForCustomer(Integer customerId);
    ChallanDTO createSingleTypeChallan(ChallanDTO dto, String userName);
    ChallanDTO getChallanById(int id);
    List<ChallanDTO> getAllChallans();
    ResponseEntity<ChallanDTO> updateChallan(int id, ChallanDTO challanDTO , String userName);
    void deleteChallan(int id);
    ResponseEntity<String> deleteMultipleChallans(List<Integer> ids);
    ChallanDTO entityToDto(Challan challan);
    Challan dtoToEntity(ChallanDTO challan);
    List<ChallanItem> dtoItemsToEntities(List<ChallanItemDTO> dtos, Challan challan , Integer currentChallanId);
    List<ChallanItemDTO> entityItemsToDtos(List<ChallanItem> items);
    List<String> getChallanByCustomerId(int id);
    ChallanDTO getChallanByChallanNumber(String challanNumber);
    Page<ChallanDTO> getChallansPage(Pageable pageable);
	DashboardSummaryDTO getProductDashBoardSummary();
	Page<ChallanDTO> searchPassbook(String name, String contactNumber, String srNo, int page, int size);
	public Page<ChallanDTO> searchChallans(String name,String contactNumber,String email,String challanType,String fromDateStr,String toDateStr,int page,int size); 
//	Page<ChallanDTO> getPassbook(int page , int size);
	Page<ChallanDTO> getDeliveredChallanByDate(String fromDate,String toDate ,int page , int size);
	long getDeliveredChallanCount();
	Page<ChallanDTO> searchByPoOrSite(String po, String site, int page, int size);
	Page<ChallanDTO> getReceivedChallans(int page , int size);
	public byte[] getCustomerStatementPdf(int customerId);
	public byte[] generateStatementPdfForMultipleChallans(List<ChallanDTO> list);
	public byte[] generateStatementPdfForSingleChallans(String challanNumber);
	Page<ChallanDTO> getChallansByCustomerId(int id , int page , int size);
	Page<ChallanDTO> getChallanByDate(String fromDate,String toDate ,int page , int size);
	public void deleteReceivedChallan(int receivedChallanId);
	public void deleteDeliveredChallanWithAllReturns(int deliveredChallanId);
	public List<ChallanDTO> getAllDeliveredChallans(String fromDate, String toDate);
	public Page<ChallanDTO> getPassbook(int page, int size);
	public Page<ChallanDTO> searchDeliveredPassbook(String name,String contactNumber,String srNo,String poNumber,String siteLocation,String fromDate, String toDate,String itemName,Pageable pageable);
	public List<ChallanItemDTO> getCustomersInventoryItems(int customerId);
	public List<PassbookSummaryDTO> getCustomersPassbookSummary(Integer customerId , String fromDate, String toDate);
//	Double findPreviousNewDeposite(@Param("customerId") Integer customerId);
}
