// src/main/java/com/snowCool/serviceImpl/ChallanServiceImpl.java
package com.snowCool.serviceImpl;

import com.snowCool.ExcelGenerator.ChallanExcel;
import com.snowCool.controller.CustomerCylinderTransactionController;
import com.snowCool.dto.*;
import com.snowCool.exception.CustomException;
import com.snowCool.model.*;
import com.snowCool.pdfgenerator.StatementPdfGenerator;
import com.snowCool.repositories.*;
import com.snowCool.service.ChallanService;
import com.snowCool.service.ReminderService;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@Transactional
public class ChallanServiceImpl implements ChallanService {

    @Autowired private ChallanRepository challanRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private ApplicationSettingsRepository appSettingsRepository;
    @Autowired private CustomerInventoryRepository customerInventoryRepository;
    @Autowired private ReminderService reminderService;
    @Autowired private GoodsItemsRepository goodsItemsRepository;
    @Autowired private CylinderTransactionRepository  cylinderTransactionRepository;
    @Autowired private StatementPdfGenerator statementPdfGenerator;
    @Autowired private ChallanExcel challanExcel;

    public Challan dtoToEntity(ChallanDTO dto) {
        Challan challan = new Challan();
       
//        System.out.println(dto);
       
        Customer customer = checkRecomputing(dto.getCustomerId());
        
//        Customer customer = customerRepository.findById(dto.getCustomerId())
//            .orElseThrow(() -> new CustomException("Customer not found: " + dto.getCustomerId(), HttpStatus.NOT_FOUND));
        challan.setCustomer(customer);
        challan.setSiteLocation(dto.getSiteLocation());
        challan.setVehicleNumber(dto.getVehicleNumber());
        challan.setDriverName(dto.getDriverName());
        challan.setDriverNumber(dto.getDriverNumber());
        challan.setTransporter(dto.getTransporter());
        challan.setDate(dto.getDate());
        challan.setDeliveryDetails(dto.getDeliveryDetails());
        challan.setPurchaseOrderNo(dto.getPurchaseOrderNo());
//        challan.setDeposite(dto.getDeposite());
        challan.getReturnedAmount().add(normalizeZero(dto.getReturnedAmount()));
        challan.setDepositeNarration(dto.getDepositeNarration());
        challan.setDeliveredChallanNo(dto.getDeliveredChallanNo());
        
      ;
        
        if (dto.getChallanType() != null) {
            challan.setChallanType(dto.getChallanType());
        } else {
            challan.setChallanType(ChallanType.RECEIVED);
        }
       
        return challan;
    }

    public ChallanDTO entityToDto(Challan challan) {
        ChallanDTO dto = new ChallanDTO();
        dto.setId(challan.getId());
        dto.setCustomerId(challan.getCustomer().getId());
        dto.setCustomerName(challan.getCustomer().getName());
        dto.setVehicleNumber(challan.getVehicleNumber());
        dto.setDriverName(challan.getDriverName());
        dto.setTransporter(challan.getTransporter());
        dto.setChallanNumber(challan.getChallanNumber());
        dto.setDriverNumber(challan.getDriverNumber());
        dto.setDate(challan.getDate()); 
        dto.setSiteLocation(challan.getSiteLocation());
//        dto.setDeposite(challan.getDeposite());
        double recentAmount = challan.getReturnedAmount().getLast();
        System.out.println(recentAmount);
        dto.setReturnedAmount(recentAmount);
        dto.setDeliveryDetails(challan.getDeliveryDetails());
        dto.setPurchaseOrderNo(challan.getPurchaseOrderNo());
        dto.setDepositeNarration(challan.getDepositeNarration());
        dto.setDeliveredChallanNo(challan.getDeliveredChallanNo());
        dto.setItems(entityItemsToDtos(challan.getItems()));
        dto.setCreatedBy(challan.getCreatedBy());
        if (challan.getChallanType() != null) {
            dto.setChallanType(challan.getChallanType());
        } else {
            dto.setChallanType(ChallanType.RECEIVED);
        }
        
//        System.out.println(dto);
        return dto;
    }

//    public List<ChallanItem> dtoItemsToEntities(
//            List<ChallanItemDTO> dtos,
//            Challan challan,
//            Integer currentChallanId) {
//
//        if (dtos == null || dtos.isEmpty()) {
//            return new ArrayList<>();
//        }
//
//        Integer customerId = challan.getCustomer().getId();
//        String challanDate = challan.getDate();
//        Customer customer = challan.getCustomer();
//
//        return dtos.stream().map(dto -> {
//            ChallanItem item = new ChallanItem();
//
//            item.setChallan(challan);
//            item.setName(dto.getName());
//            item.setDeliveredQty(dto.getDeliveredQty());
//            item.setReceivedQty(dto.getReceivedQty());
//            item.setSrNo(dto.getSrNo());
//            item.setGoodsItemId(dto.getGoodsItemId());
//            item.setType(dto.getType());
//
//            // Step 1: Try historical challans first
//            Integer historicalClosing = challanRepository
//                    .findLatestClosingBalanceBeforeThisChallan(
//                            customerId,
//                            dto.getName(),
//                            challanDate,
//                            currentChallanId
//                    )
//                    .orElse(null);
//
//            int openingBalance;
//            if (historicalClosing != null) {
//                openingBalance = historicalClosing;
//            } else {
//                // Step 2: First transaction → use dedicated opening item
//                openingBalance = customer.getOpeningBalanceForItem(dto.getGoodsItemId(), dto.getName())
//                        .orElse(0);  // Default to 0 if not found
//
//                if (openingBalance != 0) {
//                    System.out.println("Using customer opening item balance for new item '{}': {}"+ dto.getName() + openingBalance);
//                } else {
//                	System.out.println("No opening balance defined for new item '{}'. Using 0." + dto.getName());
//                }
//            }
//
//            item.setOpeningBalance(openingBalance);
//
//            // Calculate closing
//            if (challan.getChallanType() == ChallanType.DELIVERED) {
//                item.setClosingBalance(openingBalance + dto.getDeliveredQty());
//            } else {
//                item.setClosingBalance(openingBalance - dto.getReceivedQty());
//            }
//
//            return item;
//        }).collect(Collectors.toList());
//    }
    
    public List<ChallanItem> dtoItemsToEntities(
            List<ChallanItemDTO> dtos,
            Challan challan,
            Integer currentChallanId) {

        if (dtos == null || dtos.isEmpty()) {
            return new ArrayList<>();
        }

        Integer customerId = challan.getCustomer().getId();
        String challanDate = challan.getDate();
        Customer customer = challan.getCustomer();
        ChallanType challanType = challan.getChallanType();

        // Track last closing balance per item name (lowercase for case-insensitivity)
        Map<String, Integer> currentBalances = new HashMap<>();

        List<ChallanItem> items = new ArrayList<>();

        for (ChallanItemDTO dto : dtos) {  // Sequential loop to chain balances
            ChallanItem item = new ChallanItem();

            item.setChallan(challan);
            item.setName(dto.getName());
            item.setDeliveredQty(dto.getDeliveredQty());
            item.setReceivedQty(dto.getReceivedQty());
            item.setSrNo(dto.getSrNo());
            item.setGoodsItemId(dto.getGoodsItemId());
            item.setType(dto.getType());

            String key = dto.getName() != null ? dto.getName().toLowerCase() : "";

            int openingBalance;
            if (currentBalances.containsKey(key)) {
                // Use previous item's closing in this challan
                openingBalance = currentBalances.get(key);
            } else {
                // Step 1: Try historical challans first
                Integer historicalClosing = challanRepository
                        .findLatestClosingBalanceBeforeThisChallan(
                                customerId,
                                dto.getName(),
                                challanDate,
                                currentChallanId
                        )
                        .orElse(null);

                if (historicalClosing != null) {
                    openingBalance = historicalClosing;
                } else {
                    // Step 2: First transaction → use dedicated opening item
                    openingBalance = customer.getOpeningBalanceForItem(dto.getGoodsItemId(), dto.getName())
                            .orElse(0); // Default to 0 if not found

                    if (openingBalance != 0) {
                        System.out.println("Using customer opening item balance for new item '" + dto.getName() + "': " + openingBalance);
                    } else {
                        System.out.println("No opening balance defined for new item '" + dto.getName() + "'. Using 0.");
                    }
                }
                // Cache the initial opening for this name (no put yet—wait for closing)
            }

            item.setOpeningBalance(openingBalance);

            // Calculate delta and closing
            int delta = (challanType == ChallanType.DELIVERED)
                    ? dto.getDeliveredQty()
                    : -dto.getReceivedQty();
            int closingBalance = openingBalance + delta;
            item.setClosingBalance(closingBalance);

            // Update the current balance for next items with same name
            currentBalances.put(key, closingBalance);

            items.add(item);
        }

        return items;
    }

    public List<ChallanItemDTO> entityItemsToDtos(List<ChallanItem> items) {
        if (items == null) return null;
        return items.stream().map(item -> {
            ChallanItemDTO dto = new ChallanItemDTO();
            dto.setId(item.getId());
            dto.setName(item.getName());
            dto.setDeliveredQty(item.getDeliveredQty());
            dto.setReceivedQty(item.getReceivedQty());
            dto.setSrNo(item.getSrNo());
            dto.setGoodsItemId(item.getGoodsItemId());
            dto.setType(item.getType());
            dto.setOpeningBalance(item.getOpeningBalance());
            dto.setClosingBalance(item.getClosingBalance());
            return dto;
        }).collect(Collectors.toList());
    }

    private String formatChallanNumber(ApplicationSettings s, ChallanType type) {
        LocalDate now = LocalDate.now();
        String policy = s.getChallanSequenceResetPolicy();
        LocalDate last = s.getSequenceLastResetDate();
        boolean reset = false;
        if (policy != null) {
            switch (policy.toUpperCase()) {
                case "YEAR": reset = last == null || last.getYear() != now.getYear(); break;
                case "MONTH": reset = last == null || last.getYear() != now.getYear() || last.getMonthValue() != now.getMonthValue(); break;
                case "DAY": reset = last == null || !last.equals(now); break;
            }
        }
        if (reset) {
            s.setChallanSequence(1);
            s.setSequenceLastResetDate(now);
        }
        int next = s.getChallanSequence() == null || s.getChallanSequence() < 1 ? 1 : s.getChallanSequence();
        String year = String.valueOf(now.getYear());
        String yy = year.substring(2);
        String mm = String.format("%02d", now.getMonthValue());
        String dd = String.format("%02d", now.getDayOfMonth());
        String prefix = type == ChallanType.DELIVERED ? "DLV-" : "RCV-";
        if (s.getInvoicePrefix() != null && !s.getInvoicePrefix().isEmpty()) {
            prefix = s.getInvoicePrefix();
        }
        String format = s.getChallanNumberFormat();
        if (format == null || format.isEmpty()) {
            format = prefix + "{YYYY}-{SEQ:5}";
        }
        String result = format
            .replace("{YYYY}", year)
            .replace("{YY}", yy)
            .replace("{MM}", mm)
            .replace("{DD}", dd);
       
        Pattern p = Pattern.compile("\\{SEQ:(\\d+)\\}");
        Matcher m = p.matcher(result);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int width = Integer.parseInt(m.group(1));
            String padded = String.format("%0" + width + "d", next);
            m.appendReplacement(sb, Matcher.quoteReplacement(padded));
        }
        m.appendTail(sb);
        result = sb.toString();
        if (result.contains("{SEQ}")) {
            result = result.replace("{SEQ}", String.valueOf(next));
        }
        s.setChallanSequence(next + 1);
        s.setSequenceLastResetDate(now);
        return result;
    }

    private String newChallanNumberFormat(ApplicationSettings settings, ChallanType type) {
        LocalDateTime now = LocalDateTime.now();
        int year = now.getYear();
        int startYear;
        int endYear;
        if (now.getMonthValue() < 4) {
            startYear = year % 100 - 1;
            endYear = year % 100;
        } else {
            startYear = year % 100;
            endYear = year % 100 + 1;
        }
        String prefix = (settings.getInvoicePrefix() != null && !settings.getInvoicePrefix().isBlank()) ? settings.getInvoicePrefix().trim() : "SCT";
        int seq = settings.getChallanSequence() == null ? 1 : settings.getChallanSequence();
        String seqStr = String.format("%02d", seq); // zero-pad to 2 digits
        String base = prefix +( type == ChallanType.DELIVERED ? "/D" : "/R") + "/" + startYear + "-" + endYear + "/" + seqStr;
       
        settings.setChallanSequence(seq + 1);
        return base;
    }

    @Transactional
    public String updateDeliveredChallanItemsReceivedQuantityAndReceivedChallanNos(
            String deliveredChallanNo,
            List<ChallanItemDTO> receivedItemDtos, String receivedChallanNo) {
        Challan deliveredChallan = challanRepository.findChallanByChallanNumber(deliveredChallanNo);
        if (deliveredChallan == null) {
            throw new CustomException("Delivered Challan not found: " + deliveredChallanNo, HttpStatus.NOT_FOUND);
        }
        if (deliveredChallan.getChallanType() != ChallanType.DELIVERED) {
            throw new CustomException("Not a DELIVERED challan", HttpStatus.BAD_REQUEST);
        }
       
        int totalUpdated = 0;
        for (ChallanItemDTO dto : receivedItemDtos) {
            Integer originalItemId = dto.getId();
            int receivedQty = dto.getReceivedQty() != 0 ? dto.getReceivedQty() : 0;
            if (originalItemId == null || originalItemId <= 0 || receivedQty <= 0) {
                continue;
            }
            Optional<ChallanItem> match = deliveredChallan.getItems().stream()
                .filter(item -> item.getId() != 0 && item.getId() == originalItemId)
                .findFirst();
            if (match.isPresent()) {
                ChallanItem deliveredItem = match.get();
                int newTotal = deliveredItem.getReceivedQty() + receivedQty;
                if (newTotal > deliveredItem.getDeliveredQty()) {
                    throw new CustomException("Cannot receive more than delivered", HttpStatus.BAD_REQUEST);
                }
                deliveredItem.setReceivedQty(newTotal);
                totalUpdated++;
                System.out.println("Updated: " + deliveredItem.getName() + " → receivedQty = " + newTotal);
            }
        }
//       
//        if (deliveredChallan.getReceivedChallanNos() == null) {
//            deliveredChallan.setReceivedChallanNos(new ArrayList<>());
//        }
//        List<String> receivedChallanNos = deliveredChallan.getReceivedChallanNos();
//        receivedChallanNos.add(receivedChallanNo);
//        deliveredChallan.setReceivedChallanNos(receivedChallanNos);
       
        if (totalUpdated > 0) {
            challanRepository.save(deliveredChallan);
        }
        return "Updated " + totalUpdated + " items in Delivered Challan: " + deliveredChallanNo;
    }

    private void applyInventoryEffects(Challan challan, boolean apply) {
    	
    	if(apply)
    	{	
    	 if (challan == null || challan.getItems() == null) return;
         Integer customerId = challan.getCustomer().getId();
         for (ChallanItem it : challan.getItems()) {
             Integer goodsId = it.getGoodsItemId();
             Optional<CustomerInventory> opt = customerInventoryRepository
                 .findByCustomerIdAndGoodsItemId(customerId, goodsId);
             CustomerInventory ci = opt.orElse(new CustomerInventory());
            
             System.out.println("Customer Inventory Current : " + ci);
             	
             ci.setCustomerId(customerId);
             ci.setGoodsItemId(goodsId);
             ci.setGoodsName(it.getName());
             if(challan.getChallanType() == ChallanType.DELIVERED)
             {
            	 ci.setQtyDelivered(Math.max((ci.getQtyDelivered() == null ? 0 : ci.getQtyDelivered()) + it.getDeliveredQty(), 0));
            	 ci.setQtyBalance(ci.getQtyBalance()+it.getDeliveredQty());
             }
             else
             {
            	 ci.setQtyReceived(Math.max((ci.getQtyReceived() == null ? 0 : ci.getQtyReceived()) + it.getReceivedQty(), 0));
            	 ci.setQtyBalance(ci.getQtyBalance() - it.getReceivedQty());
             }
             ci.setLastUpdated(LocalDateTime.now());
             
             customerInventoryRepository.save(ci);
             System.out.println("Updated Inventory : " + ci);
         }
    	}
    	else
    	{
    		if (challan == null || challan.getItems() == null) return;
            Integer customerId = challan.getCustomer().getId();
            for (ChallanItem it : challan.getItems()) {
                Integer goodsId = it.getGoodsItemId();
                Optional<CustomerInventory> opt = customerInventoryRepository
                    .findByCustomerIdAndGoodsItemId(customerId, goodsId);
                CustomerInventory ci = opt.orElse(null);                
                
                System.out.println("Customer Inventory Current : " + ci);
                
                if(ci==null)
                {
               	 throw new CustomException("Inventory Doesn't Exists", HttpStatus.NOT_FOUND);
                }
                if(challan.getChallanType() == ChallanType.DELIVERED)
                {
                	System.out.println("Previous Delivered Qty : " +ci.getQtyDelivered());
                	System.out.println("Rollback Qty : "+it.getDeliveredQty());
               	 ci.setQtyDelivered(Math.max((ci.getQtyDelivered() == null ? 0 : ci.getQtyDelivered()) - it.getDeliveredQty(), 0));
               	 ci.setQtyBalance(ci.getQtyBalance()-it.getDeliveredQty());
                }
                else
                {
                	System.out.println("Previous Received Qty : " +ci.getQtyReceived());
                	System.out.println("Rollback Qty : "+it.getReceivedQty());
               	 ci.setQtyReceived(Math.max((ci.getQtyReceived() == null ? 0 : ci.getQtyReceived()) - it.getReceivedQty(), 0));
               	 ci.setQtyBalance(ci.getQtyBalance() + it.getReceivedQty());
                }
                ci.setLastUpdated(LocalDateTime.now());
                customerInventoryRepository.save(ci);
                System.out.println("Inventory effect Rolled Back : "+ci);
            }
        }
    }
    
    private double normalizeZero(double value) { 
        return value == 0.0 ? 0.0 : value;  // forces +0.0
        // or more aggressive:
        // return value == 0.0 || value == -0.0 ? 0.0 : value;
    }
    
    
    public void saveTransaction(String userName , Challan challan) 
    {
    	 if (challan == null || challan.getItems() == null) throw new CustomException("Challan Not Present", HttpStatus.NOT_FOUND);
         Customer customer = challan.getCustomer();
 
         for (ChallanItem it : challan.getItems()) 
         {
        	 CylinderTransaction cylinderTransaction = new CylinderTransaction();
        	 
        	 cylinderTransaction.setChallan(challan);
        	 cylinderTransaction.setCustomer(customer);
        	 cylinderTransaction.setUnit("Nos");
        	 
        	 if(challan.getChallanType() == ChallanType.DELIVERED)
        	 {
        		 cylinderTransaction.setTransactionType(ChallanType.DELIVERED);
        		 cylinderTransaction.setQuantity(it.getDeliveredQty());
        	 }
        	 else
        	 {
        		 cylinderTransaction.setTransactionType(ChallanType.RECEIVED);
        		 cylinderTransaction.setQuantity(it.getReceivedQty());
        	 }
        	 
        	 cylinderTransaction.setItemName(it.getName());
        	 
        	 cylinderTransaction.setCreatedBy(userName);
        
        	 cylinderTransactionRepository.save(cylinderTransaction);
         }
         
//         double customerDeposite = challan.getCustomer().getOpeningBalance();
//         LinkedList<Double> amountList = challan.getReturnedAmount();
//         
//         
//         System.out.println(customerDeposite);
//         System.out.println("Amount List : " +amountList);
//         
//
//         if (amountList == null || amountList.isEmpty()) {
//             // No returned amount, skip or handle accordingly
//             System.out.println("No returned amounts provided.");
//         } else {
////             double returnedAmountToAdd = 0.0;
//
//             if (amountList.size() == 1) {
//                 customerDeposite += amountList.get(0);  // Just use the single value
//             } else if (amountList.size() > 1) {
//                 // You want difference: last added - previous
//                 Double latest = amountList.getLast();
//                 System.out.println("Latest Amount : "+latest);
//                 Double previous = amountList.get(amountList.size() - 2);
////                 returnedAmountToAdd = latest - previous;
//                 System.out.println("Previous Amount : "+previous);
//                 
//                 customerDeposite -= previous;
//                 customerDeposite += latest;
//             }
//
//          
//             System.out.println("Updated Deposite: " + customerDeposite);
//         }
//         
////         System.out.println("Previous Deposite : "+customerDeposite);
//         
////         customerDeposite += challan.getDeposite();
//         
//         customer.setOpeningBalance(customerDeposite);
//         System.out.println("Updated Deposite : "+customerDeposite);
         customerRepository.save(customer);
//         return customerDeposite;
    }

    @Async
    @Transactional
    public void createInitialChallansAsync(ChallanDTO challanDto, String userName,Customer customer) {
        try {
            // This calls your existing synchronous method
            List<ChallanDTO> created = createChallan(challanDto, userName,customer);
            System.out.println("Async initial challans created successfully for customer: {}" + challanDto.getCustomerId());
        } catch (Exception e) {
        	 System.out.println("Async challan creation failed" + e);
            // Optional: send admin email, push to queue for retry, etc.
        }
    }
    
    
    @Override
    @Transactional
    public List<ChallanDTO> createChallan(ChallanDTO dto, String userName,Customer customer) {
        Challan challanTemplate = dtoToEntity(dto); // Template for common fields

        
        // Group items by type: delivered vs received
        
        dto.setCustomerId(customer.getId());
        
        List<ChallanItemDTO> deliveredItems = new ArrayList<>();
        List<ChallanItemDTO> receivedItems = new ArrayList<>();

        for (ChallanItemDTO itemDto : dto.getItems()) {
            boolean hasDelivered = itemDto.getDeliveredQty() != 0 && itemDto.getDeliveredQty() > 0;
            boolean hasReceived = itemDto.getReceivedQty() != 0 && itemDto.getReceivedQty() > 0;

            if (hasDelivered) {
                deliveredItems.add(itemDto);
            }
            if (hasReceived) {
                receivedItems.add(itemDto);
            }
        }

        List<ChallanDTO> createdChallans = new ArrayList<>();
        ChallanDTO primaryChallanDto = null; // Primary for deposit

        // Create DELIVERED challan if needed
        if (!deliveredItems.isEmpty()) {
            ChallanDTO deliveredDto = new ChallanDTO();
            BeanUtils.copyProperties(dto, deliveredDto); // Copy common fields
            deliveredDto.setItems(deliveredItems);
            deliveredDto.setChallanType(ChallanType.DELIVERED);

            ChallanDTO createdDelivered = createSingleTypeChallan(deliveredDto, userName);
            createdChallans.add(createdDelivered);
            primaryChallanDto = createdDelivered; // Delivered is primary
        }

        // Create RECEIVED challan if needed
        if (!receivedItems.isEmpty()) {
            ChallanDTO receivedDto = new ChallanDTO();
            BeanUtils.copyProperties(dto, receivedDto);
            receivedDto.setItems(receivedItems);
            receivedDto.setChallanType(ChallanType.RECEIVED);

            ChallanDTO createdReceived = createSingleTypeChallan(receivedDto, userName);
            createdChallans.add(createdReceived);

            // If no delivered challan, received becomes primary
            if (primaryChallanDto == null) {
                primaryChallanDto = createdReceived;
            }
        }

        // No valid items → error
        if (createdChallans.isEmpty()) {
            throw new CustomException("No valid items with delivered or received quantity", HttpStatus.BAD_REQUEST);
        }

        // Apply deposit ONCE on the primary challan
     // Apply deposit ONCE on the primary challan
//        if (dto.getDeposite() != 0 && dto.getDeposite() != 0) {
//            // Use the ID directly from the primary DTO (already set during creation!)
//            Integer primaryId = primaryChallanDto.getId();
//
//            if (primaryId == 0) {
//                throw new CustomException("Primary challan ID is null after creation", HttpStatus.INTERNAL_SERVER_ERROR);
//            }
//
//            Challan primaryChallan = challanRepository.findById(primaryId)
//                .orElseThrow(() -> new CustomException("Primary challan not found in database (ID: " + primaryId + ")", HttpStatus.INTERNAL_SERVER_ERROR));
//
//            double updatedDeposite = saveTransaction(userName, primaryChallan);
////            primaryChallan.setDeposite(updatedDeposite);
//            challanRepository.save(primaryChallan);
//
//            // Update DTOs in the response list
//            for (ChallanDTO cd : createdChallans) {
//                if (cd.getId() == primaryId) {
//                    cd.setDeposite(updatedDeposite);
//                }
//            }
//        }

        return createdChallans;
    }
    // Updated method to calculate balances with real challan ID
    
    public ChallanDTO createSingleTypeChallan(ChallanDTO dto, String userName) {
        Challan challan = dtoToEntity(dto);
        
        Customer customer = checkRecomputing(dto.getCustomerId());
   // --- Challan Number Generation (unchanged) ---
        ApplicationSettings s = appSettingsRepository.findTopByOrderByIdAsc()
            .orElseGet(() -> {
                ApplicationSettings settings = new ApplicationSettings();
                settings.setInvoicePrefix("SCT");
                settings.setChallanSequence(1);
                settings.setChallanSequenceResetPolicy("YEAR");
                return appSettingsRepository.save(settings);
            });

        String challanNo = (dto.getChallanNumber() != null && "AUTO".equalsIgnoreCase(dto.getChallanNumber()))
            ? newChallanNumberFormat(s, challan.getChallanType())
            : (dto.getChallanNumber() != null && !dto.getChallanNumber().isBlank()
                ? dto.getChallanNumber()
                : newChallanNumberFormat(s, challan.getChallanType()));

        challan.setChallanNumber(challanNo);
        challan.setCreatedBy(userName);
        
//        challan.setNewDeposite(challan.getDeposite() + challan.getReturnedAmount().getLast());
        appSettingsRepository.save(s);

        // Temporary save to get ID for balance calculation
        Challan tempSaved = challanRepository.save(challan);

        // Calculate correct opening balances using real ID
        List<ChallanItem> newItems = dtoItemsToEntities(dto.getItems(), tempSaved, tempSaved.getId());

        // Attach items
        tempSaved.setItems(newItems);

        // NO deposit here - handled in main method

        // Final save
        Challan saved = challanRepository.save(tempSaved);
        
        double runningBalance = customer.getRunningBalance();
        runningBalance += challan.getReturnedAmount().getLast();
        
        customer.setRunningBalance(runningBalance);
        
        customerRepository.save(customer);

        if (saved == null) {
            throw new CustomException("Failed To Save Challan", HttpStatus.BAD_REQUEST);
        }

        // Apply inventory snapshot update (type-specific)
        applyInventoryEffects(saved, true);

        // Background recompute for future challans
        recomputeFutureChallansIfBackdated(saved);

        // Notification (non-blocking)
        try {
            reminderService.sendChallanCreatedNotification(saved);
        } catch (Exception e) {
            System.err.println("Failed to send challan-created notification for challan " + saved.getChallanNumber());
            e.printStackTrace();
        }

        ChallanDTO resultDto = entityToDto(saved);
        // Important: Ensure the DTO has the correct ID
        resultDto.setId(saved.getId());

        return resultDto;
    }
   
    
    @Async // Run in background to avoid blocking HTTP request
    @Transactional
    public void recomputeAllChallansForCustomer(Integer customerId) {
        try {
            // Get ALL challans for this customer, sorted by date + ID
        	
        	System.out.println("Recomputing All Challans Started");
        	
        	Customer customer = customerRepository.findById(customerId).orElse(null);
        	
        	if(customer == null)
        	{
        		throw new CustomException("Customer Not Found ", HttpStatus.NOT_FOUND);
        	}
        	else
        	{
        		customer.setIsRecomputing(true);
        		customerRepository.save(customer);
        	}
        	
            List<Challan> allChallans = challanRepository.findAllByCustomerIdOrderByDateAscIdAsc(customerId);
            
            if (allChallans.isEmpty()) {
               System.out.println("No challans to recompute for customer {} " + customerId);
               customer.setIsRecomputing(false);
       			customerRepository.save(customer);
                return;
            }

            System.out.println("Recomputing ALL {} challans for customer {} due to initial stock change"+ 
                     allChallans.size()+ customerId);

            // Recompute each one (will recalculate opening/closing based on current initial + previous)
            for (Challan challan : allChallans) {
                recomputeSingleChallanBalances(challan);
                challanRepository.save(challan);
            }
            
            customer.setIsRecomputing(false);
    		customerRepository.save(customer);

            System.out.println("Successfully recomputed all challans for customer {}"+ customerId);
        } catch (Exception e) {
        	System.out.println("Failed to recompute challans for customer {}: {}" + customerId + e.getMessage() + e);
            // Optional: send alert/email to admin
        }
    }
    
    @Transactional
    @Async
    private void recomputeFutureChallansIfBackdated(Challan insertedChallan) {
        Integer customerId = insertedChallan.getCustomer().getId();
        String insertedDate = insertedChallan.getDate();
        Integer insertedId = insertedChallan.getId();
        
        Customer customer = customerRepository.findById(customerId).orElse(null);
    	
    	if(customer == null)
    	{
    		throw new CustomException("Customer Not Found ", HttpStatus.NOT_FOUND);
    	}
    	else
    	{
    		customer.setIsRecomputing(true);
    		customerRepository.save(customer);
    	}

        // Find all challans AFTER this one (later date OR same date + higher id)
        List<Challan> futureChallans = challanRepository.findFutureChallansForUpdate(
            customerId,
            insertedDate,
            insertedId
        );

        if (futureChallans.isEmpty()) {
        	
        	customer.setIsRecomputing(false);
    		customerRepository.save(customer);
            return;
        }

        System.out.println("Backdated challan detected (" + insertedChallan.getChallanNumber() +
                           "). Recomputing " + futureChallans.size() + " future challans...");

        for (Challan future : futureChallans) {
            recomputeSingleChallanBalances(future);
            challanRepository.save(future); // Persist updated balances
        }
        
        customer.setIsRecomputing(false);
		customerRepository.save(customer);
    }

    private void recomputeSingleChallanBalances(Challan challan) {
        Integer customerId = challan.getCustomer().getId();
        String challanDate = challan.getDate();
        Integer currentId = challan.getId();
        Customer customer = challan.getCustomer();

//        Customer previousChallanDeposite = challanRepository.findPreviousNewDepositeForUpdate(challan.getCustomer().getId(), challan.getDate(), challan.getId()).orElse(0.0);
//        
//        if(previousChallanDeposite == 0)
//        {
//        	double customerOpeningBalance = customer.getOpeningBalance();
//        	challan.setDeposite(customerOpeningBalance);
//        	challan.setNewDeposite(customerOpeningBalance + challan.getReturnedAmount().getLast());
//        	
//        }
//        else
//        {
//        	challan.setDeposite(previousChallanDeposite);
//        	challan.setNewDeposite(previousChallanDeposite + challan.getReturnedAmount().getLast());
//        }
        
        for (ChallanItem item : challan.getItems()) {
            // Get the latest closing balance BEFORE this challan
            Integer historicalClosing = challanRepository
                       .findLatestClosingBalanceBeforeThisChallan(
                               customerId,
                               item.getName(),
                               challanDate,
                               currentId
                       )
                       .orElse(null);
            

            int openingBalance;
            if (historicalClosing != null) {
                openingBalance = historicalClosing;
            } else {
                // Fallback: No previous challan closing → use customer opening items
            	openingBalance = customerRepository.findOpeningBalanceByCustomerAndItem(
            		    customerId, 
            		    item.getGoodsItemId(),        // ← Correct: use the goodsItemId field
            		    item.getName()
            		).orElse(0);

                if (openingBalance != 0) {
                    System.out.println("Using customer opening item balance for item '" + item.getName() + "': " + openingBalance);
                } else {
                    System.out.println("No opening balance defined for item '" + item.getName() + "'. Using 0.");
                }
            }

            // IMPORTANT: Set opening balance on the item
            item.setOpeningBalance(openingBalance);

            // Recalculate closing balance
            if (challan.getChallanType() == ChallanType.DELIVERED) {
                item.setClosingBalance(openingBalance + item.getDeliveredQty());
            } else {
                item.setClosingBalance(openingBalance - item.getReceivedQty());
            }
        }
    }

    @Override
    public ChallanDTO getChallanById(int id) {
        return challanRepository.findByIdWithItems(id)
            .map(this::entityToDto)
            .orElseThrow(() -> new CustomException("Challan not found: " + id, HttpStatus.NOT_FOUND));
    }

    @Override
    public List<ChallanDTO> getAllChallans() {
        return challanRepository.findAllWithItems().stream()
            .map(c -> { ChallanDTO d = entityToDto(c); d.setItems(entityItemsToDtos(c.getItems())); return d; })
            .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ResponseEntity<ChallanDTO> updateChallan(int id, ChallanDTO dto, String username) {
        Customer customer = checkRecomputing(dto.getCustomerId());

        Challan existing = challanRepository.findByIdWithItems(id)
                .orElseThrow(() -> new CustomException("Challan not found: " + id, HttpStatus.NOT_FOUND));

        // Step 1: Reverse previous inventory effects (rollback old quantities)
        applyInventoryEffects(existing, false);

        // Step 2: Update main challan fields (with null-safe checks)
        if (dto.getCustomerId() != 0 && (existing.getCustomer() == null ||
                existing.getCustomer().getId() != dto.getCustomerId())) {
            existing.setCustomer(customer);
        }

        if (dto.getSiteLocation() != null && !dto.getSiteLocation().equals(existing.getSiteLocation())) {
            existing.setSiteLocation(dto.getSiteLocation());
        }

        if (dto.getVehicleNumber() != null && !dto.getVehicleNumber().equals(existing.getVehicleNumber())) {
            existing.setVehicleNumber(dto.getVehicleNumber());
        }

        if (dto.getDriverName() != null && !dto.getDriverName().equals(existing.getDriverName())) {
            existing.setDriverName(dto.getDriverName());
        }

        if (dto.getTransporter() != null && !dto.getTransporter().equals(existing.getTransporter())) {
            existing.setTransporter(dto.getTransporter());
        }

        if (dto.getDriverNumber() != null && !dto.getDriverNumber().equals(existing.getDriverNumber())) {
            existing.setDriverNumber(dto.getDriverNumber());
        }

        if (dto.getDate() != null && !dto.getDate().equals(existing.getDate())) {
            existing.setDate(dto.getDate());
        }

        if (dto.getDeliveryDetails() != null && !dto.getDeliveryDetails().equals(existing.getDeliveryDetails())) {
            existing.setDeliveryDetails(dto.getDeliveryDetails());
        }

        if (dto.getPurchaseOrderNo() != null && !dto.getPurchaseOrderNo().equals(existing.getPurchaseOrderNo())) {
            existing.setPurchaseOrderNo(dto.getPurchaseOrderNo());
        }

//        if (dto.getDeposite() != existing.getDeposite()) {  // double comparison is safe
//            existing.setDeposite(dto.getDeposite());
//        }

        if (dto.getDepositeNarration() != null && !dto.getDepositeNarration().equals(existing.getDepositeNarration())) {
            existing.setDepositeNarration(dto.getDepositeNarration());
        }
        
        System.out.println(existing.getReturnedAmount());

        // Returned amount update - with null-safety
        if (dto.getReturnedAmount() != existing.getReturnedAmount().getLast()) {
            List<Double> amounts = existing.getReturnedAmount();
            double oldLast = amounts.isEmpty() ? 0.0 : amounts.get(amounts.size() - 1);

            double currentBalance = customer.getRunningBalance() - oldLast;
            double newReturned = dto.getReturnedAmount();
            double updatedBalance = currentBalance + newReturned;

            System.out.println("DIAG: oldLast          = " + oldLast);
            System.out.println("DIAG: currentBalance   = " + currentBalance);
            System.out.println("DIAG: newReturned      = " + newReturned);
            System.out.println("DIAG: calculated       = " + updatedBalance);

            amounts.add(newReturned);

            customer.setRunningBalance(updatedBalance);

            // ← VERY IMPORTANT logs right here
            System.out.println("DIAG: AFTER setRunningBalance()");
            System.out.println("DIAG: getRunningBalance() → " + customer.getRunningBalance());
            System.out.println("DIAG: is value correct? → " + (Math.abs(customer.getRunningBalance() - updatedBalance) < 0.0001));

            // Optional: force persistence immediately
            customerRepository.saveAndFlush(customer);
            System.out.println("DIAG: AFTER saveAndFlush → " + customer.getRunningBalance());
            
            // Your original log
            System.out.println("Balance update: " + customer.getRunningBalance() +
                               " - " + oldLast + " + " + newReturned + " = " + updatedBalance);
        }

        existing.setChallanType(dto.getChallanType());
        existing.setCreatedBy(username);

        boolean isReceivedChallan = dto.getChallanType() == ChallanType.RECEIVED;

        if (isReceivedChallan) {
            if (!Objects.equals(dto.getDeliveredChallanNo(), existing.getDeliveredChallanNo())) {
                existing.setDeliveredChallanNo(dto.getDeliveredChallanNo());
                // Also add to returnedAmount list if needed (your original logic)
                existing.getReturnedAmount().add(dto.getReturnedAmount());
            }
        } else {
            existing.setDeliveredChallanNo(null);
        }

        // Step 3: Handle items (your existing logic - already quite safe)
        List<ChallanItem> currentItems = existing.getItems();

        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            Set<Integer> keptItemIds = dto.getItems().stream()
                    .filter(item -> item.getId() != 0 && item.getId() > 0)  // null-safe
                    .map(ChallanItemDTO::getId)
                    .collect(Collectors.toSet());

            currentItems.removeIf(item -> !keptItemIds.contains(item.getId()));

            for (ChallanItemDTO dtoItem : dto.getItems()) {
                if (dtoItem.getId() != 0 && dtoItem.getId() > 0) {  // null-safe
                    currentItems.stream()
                            .filter(item -> item.getId() == dtoItem.getId())
                            .findFirst()
                            .ifPresent(item -> {
                                if (dtoItem.getName() != null) item.setName(dtoItem.getName());
                                if (dtoItem.getType() != null) item.setType(dtoItem.getType());
                                item.setDeliveredQty(dtoItem.getDeliveredQty());
                                if (isReceivedChallan) {
                                    item.setReceivedQty(dtoItem.getReceivedQty());
                                }
                                if (dtoItem.getGoodsItemId() != null) item.setGoodsItemId(dtoItem.getGoodsItemId());
                                item.setSrNo(dtoItem.getSrNo() != null ? dtoItem.getSrNo() : new String[0]);
                            });
                } else {
                    ChallanItem newItem = new ChallanItem();
                    newItem.setChallan(existing);
                    if (dtoItem.getName() != null) newItem.setName(dtoItem.getName());
                    if (dtoItem.getType() != null) newItem.setType(dtoItem.getType());
                    newItem.setDeliveredQty(dtoItem.getDeliveredQty());
                    newItem.setReceivedQty(isReceivedChallan ? dtoItem.getReceivedQty() : 0);
                    if (dtoItem.getGoodsItemId() != null) newItem.setGoodsItemId(dtoItem.getGoodsItemId());
                    newItem.setSrNo(dtoItem.getSrNo() != null ? dtoItem.getSrNo() : new String[0]);
                    currentItems.add(newItem);
                }
            }
        } else {
            currentItems.clear();
        }

        // Step 4: Recalculate balances for THIS challan (critical after quantity change)
        List<ChallanItem> updatedItems = dtoItemsToEntities(
                dto.getItems(),
                existing,
                existing.getId()
        );
        existing.setItems(updatedItems);

        // Step 5: Save the updated challan
        Challan updated = challanRepository.save(existing);
        
        customerRepository.save(customer);

        // Step 6: Apply NEW inventory effects (forward)
        applyInventoryEffects(updated, true);

        // Step 7: Update transaction/deposit if needed
        saveTransaction(username, updated);

        // Step 8: CRITICAL - Recompute ALL future challans (same as backdated creation)
        recomputeFutureChallansIfBackdated(updated);

        return ResponseEntity.ok(entityToDto(updated));
    }
    
    @Override
    @Transactional
    public void deleteChallan(int id) {
        Challan challan = challanRepository.findById(id)
            .orElseThrow(() -> new CustomException("Challan not found: " + id, HttpStatus.NOT_FOUND));

        // Step 1: Get customer for deposit rollback
        Customer customer = checkRecomputing(challan.getCustomer().getId());

        // Step 2: Reverse deposit (your existing logic, slightly cleaned up)
        double challanLastReturned = challan.getReturnedAmount().isEmpty() ? 0 : challan.getReturnedAmount().getLast();

        double updatedDeposite = customer.getRunningBalance();

//         Reverse the effect of this challan's returned amount
        if (challanLastReturned > 0) {
            updatedDeposite -= challanLastReturned; // Remove added amount
        } else if (challanLastReturned < 0) {
            updatedDeposite += Math.abs(challanLastReturned); // Remove subtracted amount
        }

        customer.setRunningBalance(updatedDeposite);
        customerRepository.save(customer);

        // Step 3: Reverse inventory effects (your existing rollback)
        applyInventoryEffects(challan, false);

        // Step 4: CRITICAL - Remember customerId & date for recompute BEFORE deleting
        Integer customerId = challan.getCustomer().getId();
        String deletedDate = challan.getDate();
        Integer deletedId = challan.getId();

        // Step 5: Delete the challan
        challanRepository.delete(challan);
        
        
        
        // Step 6: Recompute ALL future challans (same logic as insert/update)
        recomputeFutureChallansAfterDeletion(customerId, deletedDate, deletedId);
    }
    
    private Customer checkRecomputing(int customerId)
    {
    	System.out.println("Recomputing Started...");
    	Customer customer = customerRepository.findById(customerId).orElse(null);
    	
    	if(customer == null)
    	{
    		throw new CustomException("Customer Not Present ", HttpStatus.NOT_FOUND);
    	}
    	else
    	{
    		if(customer.getIsRecomputing())
    		{
    			throw new CustomException("Challans for "+customer.getName()+" are Recomputing please wait...", HttpStatus.LOCKED);
    		}
    		else
    		{
    			return customer;
    		}
    	}
    }

    @Transactional
    private void recomputeFutureChallansAfterDeletion(Integer customerId, String deletedDate, Integer deletedId) {
    	
    	 Customer customer = customerRepository.findById(customerId).orElse(null);
     	
     	if(customer == null)
     	{
     		throw new CustomException("Customer Not Found ", HttpStatus.NOT_FOUND);
     	}
     	else
     	{
     		customer.setIsRecomputing(true);
     		customerRepository.save(customer);
     	}

    	
        // Find all challans that were AFTER the deleted one
        List<Challan> futureChallans = challanRepository.findFutureChallansForUpdate(
            customerId,
            deletedDate,
            deletedId
        );

        if (futureChallans.isEmpty()) {
        	 customer.setIsRecomputing(false);
             System.out.println("Customer is ReComputing set to :" +customer.getIsRecomputing());
     		customerRepository.save(customer);
            return;
        }

        System.out.println("Challan deleted (ID: " + deletedId + "). Recomputing " + futureChallans.size() + " future challans...");

        for (Challan future : futureChallans) {
            recomputeSingleChallanBalances(future);
            challanRepository.save(future); // Save updated balances
        }
        
        customer.setIsRecomputing(false);
        System.out.println("Customer is ReComputing set to :" +customer.getIsRecomputing());
		customerRepository.save(customer);
    }
    
    @Override
    @Transactional
    public ResponseEntity<String> deleteMultipleChallans(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new CustomException("No IDs provided", HttpStatus.BAD_REQUEST);
        }
        int deleted = challanRepository.deleteChallansByIds(ids);
        return deleted > 0
            ? ResponseEntity.ok("Deleted " + deleted + " challan(s)")
            : ResponseEntity.notFound().build();
    }

    @Override
    public List<String> getChallanByCustomerId(int id) {
        List<String> deliveredChallanNumbers = challanRepository.findChallanByCustomerId(id);
        if (deliveredChallanNumbers.isEmpty()) {
            throw new CustomException("No delivered challans found for customer id: " + id, HttpStatus.NOT_FOUND);
        }

        List<String> pendingChallanNumbers = deliveredChallanNumbers.stream()
            .filter(challanNo -> {
                Optional<Challan> challanOptional = challanRepository.findChallanByChallanNumberWithItems(challanNo);
                Challan challan = challanOptional.orElse(null);
                if (challan == null || challan.getItems() == null || challan.getItems().isEmpty()) {
                    return true;
                }
                return challan.getItems().stream()
                    .anyMatch(item ->
                        item.getReceivedQty() == 0 ||
                        item.getReceivedQty() < item.getDeliveredQty()
                    );
            })
            .collect(Collectors.toList());

        if (pendingChallanNumbers.isEmpty()) {
            throw new CustomException("All delivered challans for customer id " + id + " are fully returned. No pending challans.", HttpStatus.NOT_FOUND);
        }
        return pendingChallanNumbers;
    }

    @Override
    public ChallanDTO getChallanByChallanNumber(String challanNumber) {
        if (!StringUtils.hasText(challanNumber)) {
            throw new CustomException("Challan number is required", HttpStatus.BAD_REQUEST);
        }
        Challan challan = challanRepository.findDeliveredChallanByChallanNumber(challanNumber);
        if (challan == null) {
            throw new CustomException("Challan with Challan Number : " + challanNumber + " is not present", HttpStatus.NOT_FOUND);
        }
        return entityToDto(challan);
    }
    
   
    
    

    @Override
    public Page<ChallanDTO> searchChallans(
            String name,
            String contactNumber,
            String email,
            String challanType,
            String fromDate,   // already "2025-11-12"
            String toDate,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "date"));

        Page<Challan> result = challanRepository.searchChallans(
            name == null || name.isBlank() ? null : name.trim().toLowerCase(),
            contactNumber == null || contactNumber.isBlank() ? null : contactNumber.trim(),
            email == null || email.isBlank() ? null : email.trim().toLowerCase(),
            challanType == null || challanType.isBlank() ? null : challanType.trim().toUpperCase(),
            fromDate,          // pass as-is
            toDate,            // pass as-is
            pageable
        );

        return result.map(this::entityToDto);
    }

    @Override
    public Page<ChallanDTO> getChallansPage(Pageable pageable) {
        return challanRepository.findAll(pageable)
            .map(this::entityToDto);
    }

    @Override
    public DashboardSummaryDTO getProductDashBoardSummary() {
        try {
            List<Object[]> results = customerInventoryRepository.getCompleteStockSummaryForAllProducts();
            List<ProductSalesSummary> productSummaries = results.stream()
                .map(row -> new ProductSalesSummary(
                    (String) row[0],
                    ((Number) row[1]).longValue(),
                    ((Number) row[2]).longValue()
                ))
                .toList();
            Long customers = customerRepository.getTotalCustomerCount();
            Long deliveredChallans = challanRepository.getDeliveredChallanCount();
            Long receivedChallans = challanRepository.getReceivedChallanCount();
            return new DashboardSummaryDTO(
                customers != null ? customers : 0L,
                deliveredChallans != null ? deliveredChallans : 0L,
                receivedChallans != null ? receivedChallans : 0L,
                productSummaries
            );
        } catch (Exception e) {
            throw new CustomException("Failed to fetch dashboard summary", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public Page<ChallanDTO> searchPassbook(String name,
            String contactNumber,
            String srNo,
            int page,
            int size) {

    		Pageable pageable = PageRequest.of(page, size);

    		// ───── SR No. Search (highest priority) ─────
    		if (srNo != null && !srNo.trim().isEmpty()) {
    			List<ChallanDTO> dtos = searchChallansBySrNo(srNo.trim())
    					.stream()
    					.map(this::entityToDto)
    					.sorted(Comparator.comparing(ChallanDTO::getDate).reversed()) // newest first
    					.toList();

    			int start = (int) pageable.getOffset();
    			int end = Math.min(start + pageable.getPageSize(), dtos.size());

    			return new PageImpl<>(dtos.subList(start, end), pageable, dtos.size());
    		}

    		// ───── Name / Mobile Search ─────
    		boolean hasName = name != null && !name.trim().isEmpty();
    		boolean hasContact = contactNumber != null && !contactNumber.trim().isEmpty();

    		if (hasName || hasContact) {
    			return challanRepository.searchDeliveredPassbook(
    					hasName ? name.trim() : null,
    							hasContact ? contactNumber.trim() : null,
    									pageable
    					).map(this::entityToDto);
    		}

    		// ───── No search criteria → return empty page (clean UX) ─────
    		return Page.empty(pageable);
    }
    
    
    public List<Challan> searchChallansBySrNo(String query) {
        if (query == null || query.trim().isEmpty()) {
            return List.of();
        }
        return challanRepository.searchBySrNo(query.trim()); // ← Now returns sorted + no error
    }
    
    public Page<ChallanDTO> searchByPoOrSite(String po, String site, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("date").descending());

        Page<Challan> result = challanRepository.searchByPoOrSite(
            po != null && !po.trim().isEmpty() ? po.trim() : null,
            site != null && !site.trim().isEmpty() ? site.trim() : null,
            pageable
        );

        return result.map(this::entityToDto);
    }


    
    
    @Override
    public Page<ChallanDTO> getDeliveredChallanByDate(String fromDate,String toDate ,int page , int size)
    {
    	Pageable pageable = PageRequest.of(page, size, Sort.by("date").descending());
    	Page<ChallanDTO> challans = challanRepository.findDeliveredChallansByDateRange(fromDate, toDate,pageable).map(this::entityToDto);
    	
    	if(!challans.isEmpty())
    	{
    		return challans;
    	}
    	else
    	{
    		throw new CustomException("Challans from : " +fromDate+ " till : "+toDate+ "is not present." , HttpStatus.NOT_FOUND);
    	}
    }
    
    
 // ChallanService.java (or PassbookService.java)

    @Override
    public Page<ChallanDTO> searchDeliveredPassbook(
            String name,
            String contactNumber,
            String srNo,
            String poNumber,
            String siteLocation,
            String fromDate,
            String toDate,
            String itemName,
            Pageable pageable) {

        // Normalize inputs
        String trimmedName = isBlank(name) ? null : name.trim();
        String trimmedContact = isBlank(contactNumber) ? null : contactNumber.trim();
        String trimmedSrNo = isBlank(srNo) ? null : srNo.trim();
        System.out.println(trimmedSrNo);
        String trimmedPoNumber = isBlank(poNumber) ? null : poNumber.trim();
        String trimmedSite = isBlank(siteLocation) ? null : siteLocation.trim();
        String trimmedItemName = isBlank(itemName) ? null : itemName.trim().toLowerCase();
        boolean hasItemNameFilter = trimmedItemName != null;

        // Fetch raw paged challans from repository
        Page<Challan> challanPage = challanRepository.searchDeliveredPassbook(
                trimmedName,
                trimmedContact,
                trimmedSrNo,
                trimmedPoNumber,
                trimmedSite,
                trimmedItemName,  // Used in EXISTS for item/srNo filter
                fromDate,
                toDate,
                pageable
        );

        // Step 1: Filter out challans with no items (empty challans)
        List<Challan> nonEmptyChallans = challanPage.getContent().stream()
                .filter(challan -> challan.getItems() != null && !challan.getItems().isEmpty())
                .collect(Collectors.toList());

        // Step 2: Map to DTOs and apply item-level filtering (if itemName filter exists)
        List<ChallanDTO> filteredDtos = nonEmptyChallans.stream()
                .map(challan -> {
                    ChallanDTO dto = entityToDto(challan);

                    // Apply item filter only if itemName was provided
                    if (hasItemNameFilter) {
                        List<ChallanItemDTO> filteredItems = dto.getItems().stream()
                                .filter(item -> 
                                    item.getName() != null &&
                                    item.getName().toLowerCase().contains(trimmedItemName)
                                )
                                .collect(Collectors.toList());
                        
                        dto.setItems(filteredItems);
                        
                        // Optional: Skip challan entirely if no items remain after filter
                        if (filteredItems.isEmpty()) {
                            return null; // Will be filtered out in next step
                        }
                    }

                    return dto;
                })
                .filter(Objects::nonNull) // Remove any null DTOs from item filter
                .collect(Collectors.toList());

        // Step 3: Return new Page with filtered results
        // Note: Total elements may be slightly inaccurate (includes some empty ones before filter)
        //       If exact count is critical, use a separate count query (see notes below)
        return new PageImpl<>(
                filteredDtos,
                pageable,
                challanPage.getTotalElements()  // Approximate total (slightly higher is safe)
        );
    }

    private boolean isBlank(String str) {
        return str == null || str.trim().isEmpty();
    }
    
    @Override
    public long getDeliveredChallanCount()
    {
    	long  count = challanRepository.getTotalDeliveredChallansCount();
    	
    	if(count > 0)
    	{
    		return count;
    	}
    	else
    	{
    		return 0;
    	}
    }

    @Override
    public Page<ChallanDTO> getPassbook(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return challanRepository.findByChallanTypeOrderByDateDescIdDesc(ChallanType.DELIVERED, pageable).map(this::entityToDto);
    }
    
    
    @Override
    public Page<ChallanDTO>  getReceivedChallans(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return challanRepository.findByChallanTypeOrderByDateDescIdDesc(ChallanType.RECEIVED, pageable).map(this::entityToDto);
    }
    
    public byte[] getCustomerStatementPdf(int customerId)
    {
    	try 
    	{
			return statementPdfGenerator.generatePdfBytes(customerId);
		} catch (Exception e) {
			e.printStackTrace();			
		}
		return null;
    }
    
    
    
    @Override
    public byte[] generateStatementPdfForMultipleChallans(List<ChallanDTO> list) {
    	try 
    	{
    		List<Challan> challans = new ArrayList<Challan>();
    		
    		for(ChallanDTO challanDto : list)
    		{
    			Challan challan = dtoToEntity(challanDto);
    			challan.setId(challanDto.getId());
    			challan.setChallanNumber(challanDto.getChallanNumber());
    			challan.setItems(dtoItemsToEntities(challanDto.getItems(), challan , challan.getId()));   			
    			System.out.println(challan);
    			challans.add(challan);
    		}
    		
    		return statementPdfGenerator.generateMultiplePdfBytes(challans);
		} catch (Exception e) {
			e.printStackTrace();			
		}
		return null;
    }
    
   @Override
   public byte[] generateStatementPdfForSingleChallans(String challanNumber) {
	   // TODO Auto-generated method stub
	   try {
		return statementPdfGenerator.generatePdfByDeliveredChallanNo(challanNumber);
	} catch (Exception e) {
		
		e.printStackTrace();
	}
	return null;
   }
    
    @Override
    public Page<ChallanDTO> getChallansByCustomerId(int id,int page, int size) {
    	  Pageable pageable = PageRequest.of(page, size);
          return challanRepository.findByCustomerIdWithDetailsOrderByDateDesc(id,pageable).map(this::entityToDto);
    }
    
    @Override
    public Page<ChallanDTO> getChallanByDate(String fromDate, String toDate, int page, int size) 
    {
    	Pageable pageable = PageRequest.of(page, size, Sort.by("date").descending());
    	Page<ChallanDTO> challans = challanRepository.findChallansByDateRange(fromDate, toDate,pageable).map(this::entityToDto);
    	
    	if(!challans.isEmpty())
    	{
    		return challans;
    	}
    	else
    	{
    		throw new CustomException("Challans from : " +fromDate+ " till : "+toDate+ "is not present." , HttpStatus.NOT_FOUND);
    	}
    }
    
    
    @Transactional
    public void deleteReceivedChallan(int receivedChallanId) {

        Challan receivedChallan = challanRepository.findById(receivedChallanId)
                .orElseThrow(() -> new CustomException("Received challan not found", HttpStatus.NOT_FOUND));

        if (receivedChallan.getChallanType() != ChallanType.RECEIVED) {
            throw new CustomException("Only RECEIVED challans can be deleted this way", HttpStatus.BAD_REQUEST);
        }

        String deliveredChallanNo = receivedChallan.getDeliveredChallanNo();
        if (deliveredChallanNo == null || deliveredChallanNo.isBlank()) {
            // No parent → just delete
            challanRepository.delete(receivedChallan);
            return;
        }

        // Find the parent Delivered challan
        Challan deliveredChallan = challanRepository
                .findByChallanNumberAndChallanType(deliveredChallanNo, ChallanType.DELIVERED)
                .orElseThrow(() -> new CustomException(
                        "Parent Delivered challan not found: " + deliveredChallanNo, 
                        HttpStatus.NOT_FOUND));

        List<ChallanItem> receivedItems = receivedChallan.getItems();
        List<ChallanItem> deliveredItems = deliveredChallan.getItems();
        
//        if(receivedChallan.getReturnedAmount() > 0)
//        {
//        	double transaction = deliveredChallan.getReturnedAmount() - receivedChallan.getReturnedAmount();
//        	
//        	if(transaction > 0)
//        	{
//        		deliveredChallan.setReturnedAmount(transaction);
//        	}
//        	
//        }

        // Subtract receivedQty from matching items in Delivered challan
        for (ChallanItem receivedItem : receivedItems) {
            if (receivedItem.getReceivedQty() <= 0) {
                continue;
            }

            deliveredItems.stream()
                    .filter(dItem -> 
                            dItem.getName().equals(receivedItem.getName()) &&
                            Objects.equals(dItem.getType(), receivedItem.getType()) &&
                            Arrays.equals(dItem.getSrNo(), receivedItem.getSrNo())
                    )
                    .findFirst()
                    .ifPresent(dItem -> {
                        int newReceivedQty = dItem.getReceivedQty() - receivedItem.getReceivedQty();
                        dItem.setReceivedQty(Math.max(0, newReceivedQty)); // never go negative
                    });
        }

        // Remove the deleted received challan number from the parent's list
//        deliveredChallan.getReceivedChallanNos().remove(receivedChallan.getChallanNumber());

        // Save the updated Delivered challan (cascade saves items too)
        challanRepository.save(deliveredChallan);

        // Finally, delete the Received challan
        challanRepository.delete(receivedChallan);
    }
        
    @Transactional
    public void deleteDeliveredChallanWithAllReturns(int deliveredChallanId) {

        Challan deliveredChallan = challanRepository.findById(deliveredChallanId)
                .orElseThrow(() -> new CustomException("Delivered challan not found", HttpStatus.NOT_FOUND));

        if (deliveredChallan.getChallanType() != ChallanType.DELIVERED) {
            throw new CustomException("This method can only delete DELIVERED challans", HttpStatus.BAD_REQUEST);
        }

        String deliveredChallanNumber = deliveredChallan.getChallanNumber();
        if (deliveredChallanNumber == null || deliveredChallanNumber.isBlank()) {
            challanRepository.delete(deliveredChallan);
            return;
        }

        // Get all received challan numbers linked to this delivered challan
//        List<String> receivedChallanNos = new ArrayList<>(deliveredChallan.getReceivedChallanNos());

        // Delete all RECEIVED challans that reference this delivered challan number
//        if (!receivedChallanNos.isEmpty()) {
//            List<Challan> receivedChallans = challanRepository
//                    .findAllByDeliveredChallanNo(deliveredChallanNumber);
//
//            if (!receivedChallans.isEmpty()) {
//                challanRepository.deleteAll(receivedChallans);
//                System.out.println("Deleted " + receivedChallans.size() + " received challans linked to " + deliveredChallanNumber);
//            }
//        }

        // Finally delete the Delivered challan itself
        challanRepository.delete(deliveredChallan);
    }
    

    // ...
    
    private String clean(String input, String defaultValue) {
        if (input == null || input.trim().isEmpty() || "null".equalsIgnoreCase(input.trim())) {
            return defaultValue;  // null for fromDate, today for toDate
        }
        // Remove time part if present (split on space)
        return input.trim().split("\\s+")[0];  // \\s+ handles multiple spaces
    }

    @Override
    public List<ChallanDTO> getAllDeliveredChallans(String fromDate, String toDate) {
        
        // Helper to clean a date string: keep only YYYY-MM-DD part, treat "null"/empty as missing
   // Clean dates
        String effectiveFromDate = clean(fromDate, null);              // null = no lower bound
        String effectiveToDate   = clean(toDate, LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE));

        // Optional: log for debugging (remove in production)
        System.out.println("Cleaned dates → from: " + effectiveFromDate + " | to: " + effectiveToDate);

        // Fetch challans
        List<Challan> entities = challanRepository.findAllDeliveredChallansByDateRange(
            effectiveFromDate, 
            effectiveToDate
        );

        List<ChallanDTO> challans = entities.stream()
                                           .map(this::entityToDto)
                                           .toList();

        if (challans.isEmpty()) {
            String fromDisplay = effectiveFromDate != null ? effectiveFromDate : "beginning";
            throw new CustomException(
                String.format("No delivered challans found from %s till %s", 
                             fromDisplay, effectiveToDate),
                HttpStatus.NOT_FOUND
            );
        }

        return challans;
    }
    
    public List<ChallanItemDTO> getCustomersInventoryItems(int customerId)
    {
    	List<CustomerInventory> customerInventories = customerInventoryRepository.findByCustomerId(customerId);
    	
    	List<ChallanItem> challanItems = new ArrayList<ChallanItem>() ;
    	
    	for(CustomerInventory customerInventory : customerInventories )
    	{
//    		GoodsItems goodsItems = goodsItemsRepository.findById(customerInventory.getGoodsItemId()).orElse(null);
//    		
//    		if(goodsItems == null)
//    		{
//    			throw new CustomException("Item is not Present " , HttpStatus.NOT_FOUND);
//    		}
    		
    		ChallanItem challanItem = new ChallanItem();
    		challanItem.setId(customerInventory.getId());
    		challanItem.setName(customerInventory.getGoodsName());
    		challanItem.setDeliveredQty(customerInventory.getQtyDelivered());
    		challanItem.setReceivedQty(customerInventory.getQtyReceived());
    		
    		challanItems.add(challanItem);
    	}
    	
    	return entityItemsToDtos(challanItems);
    }
    
    @Override
    public List<PassbookSummaryDTO> getCustomersPassbookSummary(
            Integer customerId, 
            String fromDate, 
            String toDate) {

        // 1. Fetch transaction-based opening balances (first per product in date range)
        List<Object[]> openingList = challanRepository.getOpeningBalancesByCustomer(
            customerId, fromDate, toDate);

        // 2. Fetch transaction-based closing balances (last per product in date range)
        List<Object[]> closingList = challanRepository.getClosingBalancesWithProductName(
            customerId, fromDate, toDate);

        // 3. Build maps from transaction data
        Map<String, Integer> transactionOpeningMap = new HashMap<>();
        for (Object[] row : openingList) {
            String productName = (String) row[0];
            Integer opening = row[1] == null ? 0 : ((Number) row[1]).intValue();
            transactionOpeningMap.put(productName, opening);
        }

        Map<String, Integer> transactionClosingMap = new HashMap<>();
        for (Object[] row : closingList) {
            String productName = (String) row[0];
            Integer closing = row[1] == null ? 0 : ((Number) row[1]).intValue();
            transactionClosingMap.put(productName, closing);
        }

        // 4. Load the customer (for fallback to openingItems)
        Customer customer = customerRepository.findById(customerId)
            .orElseThrow(() -> new CustomException("Customer not found with ID: " + customerId, HttpStatus.NOT_FOUND));

        // 5. Collect all relevant products
        Set<String> allProductNames = new HashSet<>();
        allProductNames.addAll(transactionOpeningMap.keySet());
        allProductNames.addAll(transactionClosingMap.keySet());

        // Include products from CustomerOpeningItem (important for no-transaction fallback)
        customer.getOpeningItems().stream()
            .map(CustomerOpeningItem::getItemName)
            .filter(name -> name != null && !name.trim().isEmpty())
            .forEach(allProductNames::add);

        // 6. Build the result
        List<PassbookSummaryDTO> result = new ArrayList<>();

        for (String productName : allProductNames) {
            PassbookSummaryDTO dto = new PassbookSummaryDTO();
            dto.setName(productName);

            Integer openingBalance;

            // Priority 1: Use transaction opening balance if any transaction exists
            if (transactionOpeningMap.containsKey(productName) || transactionClosingMap.containsKey(productName)) {
                // If there are any transactions → use transaction opening (or 0 if missing)
                openingBalance = transactionOpeningMap.getOrDefault(productName, 0);
            } else {
                // Priority 2: No transactions at all → fallback to CustomerOpeningItem
                openingBalance = customer.getOpeningItems().stream()
                    .filter(oi -> 
                        (oi.getGoodsItemId() != null && oi.getGoodsItemId().equals(
                            goodsItemsRepository.findByNameIgnoreCase(productName)
                                .map(GoodsItems::getId)
                                .orElse(null)
                        )) ||
                        productName.equalsIgnoreCase(oi.getItemName())
                    )
                    .map(CustomerOpeningItem::getInitialClosingBalance)
                    .findFirst()
                    .orElse(0);
            }

            dto.setOpeningBalance(openingBalance);

            // Closing balance logic:
            // - If there are transactions → use the last transaction closing
            // - If NO transactions → closing balance MUST be 0 (no movement happened)
            Integer closingBalance = transactionClosingMap.containsKey(productName) 
                ? transactionClosingMap.get(productName) 
                : 0;  // <--- This is the key change you requested

            dto.setClosingBalance(closingBalance);

            result.add(dto);
        }

        // Sort alphabetically for consistent output
        result.sort(Comparator.comparing(PassbookSummaryDTO::getName));

        return result;
    }

	@Override
	public byte[] generateExcelForCustomerAndItem(Integer customerId, String itemName) throws Exception {
		
		try {
			return challanExcel.generateExcelForCustomerAndItem(customerId, itemName);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	@Override
	public byte[] generateDeliveredChallansExcel(List<ChallanDTO> deliveredList) throws Exception {
		
		try {
			return challanExcel.generateDeliveredChallansExcel(deliveredList);
		}
		catch (Exception e) {
			e.printStackTrace();
		}
		
		return null;
	}
    
//    @Override
//    public Double findPreviousNewDeposite(Integer customerId) {
//    	
//    	Double previousChallanDeposite = challanRepository.findLatestNewDepositeForCreation(customerId).orElse(null);
//    	
//    	System.out.println("Previous Challan Deposite : " +previousChallanDeposite);
//    	
//    	if(previousChallanDeposite == null)
//    	{
//    		Customer customer = customerRepository.findById(customerId).orElse(null);
//    		if(customer == null)
//    		{
//    			throw new CustomException("Customer Not Found", HttpStatus.NOT_FOUND);
//    		}
//    		else
//    		{
//    			return customer.getOpeningBalance();
//    		}
//    	}
//    	else
//    	{
//    		return previousChallanDeposite;
//    	}
//    }
    

    
//    public List<Challan> getCustomersDeliveredChallans(@PathVariable String name)
//    {
//    	
//    }
}
