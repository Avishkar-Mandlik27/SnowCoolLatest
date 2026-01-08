package com.snowCool.serviceImpl;

import com.snowCool.dto.ChallanDTO;
import com.snowCool.dto.ChallanItemDTO;
import com.snowCool.dto.CustomerDTO;
import com.snowCool.model.ApplicationSettings;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.ChallanType;
import com.snowCool.model.Customer;
import com.snowCool.model.CustomerInventory;
import com.snowCool.model.CustomerOpeningItem;
import com.snowCool.repositories.ApplicationSettingsRepository;
import com.snowCool.repositories.ChallanRepository;
import com.snowCool.repositories.CustomerInventoryRepository;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.service.ChallanService;
import com.snowCool.service.CustomerService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

import com.snowCool.exception.CustomException;

import org.hibernate.Hibernate;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CustomerServiceImpl implements CustomerService {
    @Autowired
    private CustomerRepository customerRepository;
    
    @Autowired 
    private ChallanService challanService;
    
    @Autowired 
    private ChallanRepository challanRepository;
    
    @Autowired 
    private ApplicationSettingsRepository settingsRepository;
    
    @Autowired 
    private CustomerInventoryRepository customerInventoryRepository;
    
    @PersistenceContext
    private EntityManager entityManager;  // Add this field in your service class

    public Customer dtoToEntity(CustomerDTO dto) {
        Customer c = new Customer();
        c.setName(dto.getName());
        c.setAddress(dto.getAddress());
        c.setContactNumber(dto.getContactNumber());
        c.setEmail(dto.getEmail());
        c.setReminder(dto.getReminder());
        c.setOpeningBalance(dto.getDeposite());
        c.setOpeningItems(dtoItemsToOpeningItems(dto.getItems(), c));
        return c;
    }

    public CustomerDTO entityToDto(Customer c) {
        CustomerDTO dto = new CustomerDTO();
        dto.setId(c.getId());      
        dto.setName(c.getName());
        dto.setAddress(c.getAddress());
        dto.setContactNumber(c.getContactNumber());
        dto.setEmail(c.getEmail());
        dto.setReminder(c.getReminder());
        dto.setDeposite(c.getOpeningBalance());
        dto.setItems(entityOpeningItemsToDtos(c.getOpeningItems()));
        dto.setRunningBalance(c.getRunningBalance());
        return dto;
    }
    
//    New Impl
    
 // Convert incoming DTOs to CustomerOpeningItem entities (initial stock snapshot)
    public List<CustomerOpeningItem> dtoItemsToOpeningItems(
            List<ChallanItemDTO> dtos,
            Customer customer) {

        if (dtos == null || dtos.isEmpty()) {
            return new ArrayList<>();
        }

        return dtos.stream().map(dto -> {
            CustomerOpeningItem item = new CustomerOpeningItem();

            item.setCustomer(customer);  // Link to customer
            item.setGoodsItemId(dto.getGoodsItemId());
            item.setItemName(dto.getName());
            item.setType(dto.getType());

            // Initial delivered/received quantities (from DTO)
            int initialDelivered = dto.getDeliveredQty() > 0 ? dto.getDeliveredQty() : 0;
            int initialReceived = dto.getReceivedQty() > 0 ? dto.getReceivedQty() : 0;

            // For initial stock: opening balance is always 0
            // closing balance = delivered - received (net starting cylinders)
            item.setInitialClosingBalance(initialDelivered - initialReceived);

            // Optional: store initial delivered/received for reference
            // (you can add these fields to CustomerOpeningItem if needed)
             item.setInitialDeliveredQty(initialDelivered);
             item.setInitialReceivedQty(initialReceived);

             System.out.println(initialDelivered);
             System.out.println(initialReceived);
             
            return item;
        }).collect(Collectors.toList());
    }


    public List<ChallanItemDTO> entityOpeningItemsToDtos(List<CustomerOpeningItem> items) {
        if (items == null || items.isEmpty()) {
            return new ArrayList<>();
        }

        return items.stream().map(item -> {
            ChallanItemDTO dto = new ChallanItemDTO();

            dto.setId(item.getId());
            dto.setName(item.getItemName());
            dto.setGoodsItemId(item.getGoodsItemId());
            dto.setType(item.getType());

            // For display in response / PDF:
            dto.setOpeningBalance(0); // Always 0 for initial stock

            int net = item.getInitialClosingBalance();

            if (net > 0) {
                dto.setDeliveredQty(net);      // Positive → show as delivered
                dto.setReceivedQty(0);
            } else if (net < 0) {
                dto.setDeliveredQty(0);
                dto.setReceivedQty(Math.abs(net)); // Negative → show as received (absolute)
            } else {
                dto.setDeliveredQty(0);
                dto.setReceivedQty(0);
            }

            dto.setClosingBalance(net); // True net starting balance

            return dto;
        }).collect(Collectors.toList());
    }

//   new impl 
    
    private String newChallanNumberFormat(ApplicationSettings settings , ChallanType type )
    {
    	LocalDateTime now = LocalDateTime.now();
    	int year = now.getYear();
    	
    	int startYear ;
    	int endYear;
    	
    	if(now.getMonthValue() < 4)
    	{	
    		startYear = year%100 - 1;
    		endYear = year%100;
    	}
    	else
    	{
    		startYear = year%100 ;
    		endYear = year%100 + 1;
    	}
    	String prefix = (settings.getInvoicePrefix() != null && !settings.getInvoicePrefix().isBlank()) ? settings.getInvoicePrefix().trim() : "SCT";
    	int seq = settings.getChallanSequence() == null ? 1 : settings.getChallanSequence();
    	String seqStr = String.format("%02d", seq);
    	String challan = prefix+"/"+startYear+"-"+endYear+"/"+seqStr;
    	if (type == ChallanType.RECEIVED) {
    		challan = "R-" + challan;
    	}
    	settings.setChallanSequence(seq + 1);

    	return challan;
    }
      
    @Override
    public CustomerDTO createCustomer(CustomerDTO customerDTO,String username) {
        Customer customer = dtoToEntity(customerDTO);
      
        try {
        	
        customer.setRunningBalance(customer.getOpeningBalance());
        	
        Customer saved = customerRepository.save(customer);
            
//        ChallanDTO challanDto = new ChallanDTO();
//        challanDto.setCustomerId(saved.getId());
//        challanDto.setDate(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
//        challanDto.setCustomerName(customer.getName());
//        challanDto.setSiteLocation(customer.getAddress());
//        challanDto.setDeposite(customerDTO.getDeposite());
//        challanDto.setItems(customerDTO.getItems());
//        
//        if(saved != null)
//        {
//        	challanService.createInitialChallansAsync(challanDto, username,saved);
//        }
//        	return entityToDto(saved);
        
        for (CustomerOpeningItem item : saved.getOpeningItems()) {
            CustomerInventory customerInventory = new CustomerInventory();
            customerInventory.setCustomerId(saved.getId());
            customerInventory.setGoodsItemId(item.getGoodsItemId());
            customerInventory.setGoodsName(item.getItemName());
            customerInventory.setLastUpdated(LocalDateTime.now());

            int balance = item.getInitialClosingBalance();

            if (balance > 0) {
                // Positive = initial delivered (given to customer)
                customerInventory.setQtyDelivered(balance);
                customerInventory.setQtyReceived(0);
                customerInventory.setQtyBalance(balance);
                System.out.println("Delivered Qty: " + customerInventory.getQtyDelivered());
                System.out.println("Balance Qty: " + customerInventory.getQtyBalance());
            } else if (balance < 0) {
                // Negative = initial received (returned by customer)
                customerInventory.setQtyDelivered(0);
                customerInventory.setQtyReceived(Math.abs(balance)); // positive quantity
                customerInventory.setQtyBalance(-Math.abs(balance)); // negative net
                System.out.println("Received Qty: " + customerInventory.getQtyReceived());
                System.out.println("Balance Qty: " + customerInventory.getQtyBalance());
            } else {
                // Zero balance
                customerInventory.setQtyDelivered(0);
                customerInventory.setQtyReceived(0);
                customerInventory.setQtyBalance(0);
                System.out.println("Zero initial balance for item: " + item.getItemName());
            }

            customerInventoryRepository.save(customerInventory);
        }
        
        return entityToDto(customer);
        
        }
        catch (DataIntegrityViolationException e) {
			
        	Throwable rootCause = e.getCause();
        	
        	if(rootCause instanceof  ConstraintViolationException cvex)
        	{
        		if(cvex.getConstraintName() != null)
        		{
        			if(cvex.getConstraintName().contains("contact_number"))
        			{
        				throw new CustomException("Customer with this contact number already exists", HttpStatus.BAD_REQUEST);
        			}
        			if(cvex.getConstraintName().contains("email"))
        			{
        				throw new CustomException("Customer With this Email Already Exists",HttpStatus.BAD_REQUEST);
        			}
        		}
        	}

        	throw new CustomException("Customer with this Details already exists", HttpStatus.BAD_REQUEST);
		}
       
    }

    @Override
    public CustomerDTO  getCustomerById(int id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new CustomException("Customer not found with id: " + id,HttpStatus.NOT_FOUND));
        return entityToDto(customer);
    }

    @Override
    public List<CustomerDTO> getAllCustomers() {
        return customerRepository.findAll().stream()
                .map(this::entityToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CustomerDTO updateCustomer(int id, CustomerDTO customerDTO) {
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new CustomException("Customer not found with id: " + id, HttpStatus.NOT_FOUND));
        
        applyInventoryEffects(id, existing.getOpeningItems(), true);
        
        entityManager.flush();
        entityManager.clear();

        // Safe field updates (always allowed)
        
        System.out.println("Deposite : "+customerDTO.getDeposite());
        System.out.println("Opening balance : "+existing.getOpeningBalance());
        
        if (customerDTO.getName() != null && !customerDTO.getName().equals(existing.getName())) {
            existing.setName(customerDTO.getName());
        }
        if (customerDTO.getAddress() != null && !customerDTO.getAddress().equals(existing.getAddress())) {
            existing.setAddress(customerDTO.getAddress());
        }
        if (customerDTO.getContactNumber() != null && !customerDTO.getContactNumber().equals(existing.getContactNumber())) {
            existing.setContactNumber(customerDTO.getContactNumber());
        }
        if (customerDTO.getEmail() != null && !customerDTO.getEmail().equals(existing.getEmail())) {
            existing.setEmail(customerDTO.getEmail());
        }
        if (customerDTO.getReminder() != null && !customerDTO.getReminder().equals(existing.getReminder())) {
            existing.setReminder(customerDTO.getReminder());
        }
        if (customerDTO.getDeposite() != 0 && customerDTO.getDeposite() != existing.getOpeningBalance()) {
        	
        	System.out.println("Opening Balance Updated ");
        	
        	double runningBalance = existing.getRunningBalance();
        	runningBalance -= existing.getOpeningBalance();
            existing.setOpeningBalance(customerDTO.getDeposite());
            runningBalance += customerDTO.getDeposite();
            
            existing.setRunningBalance(runningBalance);
//            isDepositUpdated = true;
            
            System.out.println(runningBalance);
        }

        boolean openingItemsChanged = false;
                
        // Handle openingItems update (same pattern as updateChallan)
        if (customerDTO.getItems() != null) {
            // Convert incoming DTOs to temporary opening items
            List<CustomerOpeningItem> incomingItems = dtoItemsToOpeningItems(customerDTO.getItems(), existing);

            // Step 1: Identify kept items by goodsItemId (like keptItemIds in challan)
            Set<Integer> keptGoodsIds = incomingItems.stream()
                    .filter(item -> item.getGoodsItemId() != null)
                    .map(CustomerOpeningItem::getGoodsItemId)
                    .collect(Collectors.toSet());

            // Step 2: Remove items not in incoming list (full sync)
            existing.getOpeningItems().removeIf(item ->
                    item.getGoodsItemId() != null && !keptGoodsIds.contains(item.getGoodsItemId())
            );
            if (!(existing.getOpeningItems().size() == keptGoodsIds.size())) {
                openingItemsChanged = true;
            }

            // Step 3: Update existing or add new
            // Ensure lazy collection is initialized
            Hibernate.initialize(existing.getOpeningItems());

            // Map existing by goodsItemId
            Map<Integer, CustomerOpeningItem> existingMap = existing.getOpeningItems().stream()
                    .filter(item -> item.getGoodsItemId() != null)
                    .collect(Collectors.toMap(CustomerOpeningItem::getGoodsItemId, item -> item));

            for (CustomerOpeningItem incoming : incomingItems) {
                Integer goodsId = incoming.getGoodsItemId();

                if (goodsId != null && existingMap.containsKey(goodsId)) {
                    // Update existing
                    CustomerOpeningItem existingItem = existingMap.get(goodsId);
                    System.out.println(existingItem);
                    int newNet = incoming.getInitialClosingBalance();
                    

                    if (existingItem.getInitialClosingBalance() != newNet) {
                        existingItem.setInitialClosingBalance(newNet);
                        existingItem.setInitialDeliveredQty(incoming.getInitialDeliveredQty());
                        existingItem.setInitialReceivedQty(incoming.getInitialReceivedQty());
                        openingItemsChanged = true;
                    }
                } else {
                    // New item → add it
                    incoming.setCustomer(existing);
                    existing.getOpeningItems().add(incoming);
                    openingItemsChanged = true;
                }
            }
        } else {
            // If no items sent → clear all (full reset)
            if (!existing.getOpeningItems().isEmpty()) {
                existing.getOpeningItems().clear();
                openingItemsChanged = true;
            }
        }

        // Save changes (cascades updates/deletes/adds)
        Customer updated = customerRepository.save(existing);
        
        System.out.println();
        System.out.println("Customer Updated");
        System.out.println();
        
        System.out.println(updated);
       
        System.out.println("Updated Items ");
        System.out.println(updated.getOpeningItems());

        applyInventoryEffects(id, updated.getOpeningItems(), false);
        
        // Sync CustomerInventory like in createCustomer (if changed)
//        if (openingItemsChanged) {  	
//        	
//        	System.out.println(prevOpeningItems);
//        	
//        	for(CustomerOpeningItem item : prevOpeningItems)
//        	{
//        		Optional<CustomerInventory> optInventory = customerInventoryRepository
//                        .findByCustomerIdAndGoodsItemId(updated.getId(), item.getGoodsItemId());
//        		
//        		CustomerInventory inventory = optInventory.orElse(new CustomerInventory()); 
//        		
//        		System.out.println("Initial Delivered : " +item.getInitialDeliveredQty());
//        		System.out.println("Initial Received : " +item.getInitialReceivedQty());
//        		
//        		if(item.getInitialDeliveredQty() > 0)
//        		{
//        			int newBalance = inventory.getQtyBalance() - item.getInitialDeliveredQty();
//        			int newDeliveredQty = inventory.getQtyDelivered() - item.getInitialDeliveredQty();
//        			
//        			System.out.println("Rollbacked balance : " +inventory.getQtyBalance()+" - "+item.getInitialDeliveredQty()+ " = "+newBalance);
//        			System.out.println("Rollbacked Delivered : " +inventory.getQtyDelivered()+" - "+item.getInitialDeliveredQty()+ " = "+newDeliveredQty);
//        			
//        			inventory.setQtyBalance(newBalance);
//        			inventory.setQtyDelivered(newDeliveredQty);
//        			
//        		}
//        		else if (item.getInitialReceivedQty() > 0)
//        		{
//        			int newBalance = inventory.getQtyBalance() + item.getInitialReceivedQty();
//        			int newReceivedQty = inventory.getQtyReceived() - item.getInitialReceivedQty();
//        			
//        			System.out.println("Rollback balance : " +inventory.getQtyBalance()+" + "+item.getInitialReceivedQty()+ " = "+newBalance);
//        			System.out.println("Rollback Received : " +inventory.getQtyReceived()+" - "+item.getInitialReceivedQty()+ " = "+newReceivedQty);
//        			
//        			inventory.setQtyBalance(newBalance);
//        			inventory.setQtyDelivered(newReceivedQty);
//        			
//        		}	
//        		
//        		customerInventoryRepository.save(inventory);
//        	}
//        	
//            for (CustomerOpeningItem item : updated.getOpeningItems()) {
//                
//            	Optional<CustomerInventory> optInventory = customerInventoryRepository
//                        .findByCustomerIdAndGoodsItemId(updated.getId(), item.getGoodsItemId());
//            	
//                CustomerInventory inventory = optInventory.orElse(new CustomerInventory());
//
//                inventory.setCustomerId(updated.getId());
//                inventory.setGoodsItemId(item.getGoodsItemId());
//                inventory.setGoodsName(item.getItemName());
//              
//                System.out.println("Initial Delivered : " +item.getInitialDeliveredQty());
//        		System.out.println("Initial Received : " +item.getInitialReceivedQty());
//
//                if(item.getInitialDeliveredQty() > 0)
//        		{
//        			int newBalance = inventory.getQtyBalance() + item.getInitialDeliveredQty();
//        			int newDeliveredQty = inventory.getQtyDelivered() + item.getInitialDeliveredQty();
//        			
//        			inventory.setQtyBalance(newBalance);
//        			inventory.setQtyDelivered(newDeliveredQty);
//        			
//        			System.out.println("Updated balance : " +inventory.getQtyBalance()+" + "+item.getInitialDeliveredQty()+ " = "+newBalance);
//        			System.out.println("Updated Delivered : " +inventory.getQtyDelivered()+" + "+item.getInitialDeliveredQty()+ " = "+newDeliveredQty);
//        			
//        		}
//        		else if (item.getInitialReceivedQty() > 0)
//        		{
//        			int newBalance = inventory.getQtyBalance() - item.getInitialReceivedQty();
//        			int newReceivedQty = inventory.getQtyReceived() + item.getInitialReceivedQty();
//        			
//        			inventory.setQtyBalance(newBalance);
//        			inventory.setQtyDelivered(newReceivedQty);
//        			
//        			System.out.println("Updated balance : " +inventory.getQtyBalance()+" - "+item.getInitialReceivedQty()+ " = "+newBalance);
//        			System.out.println("Updated Received : " +inventory.getQtyReceived()+" + "+item.getInitialClosingBalance()+ " = "+newReceivedQty);
//        			
//        		}	
//                
//                inventory.setLastUpdated(LocalDateTime.now());
//                customerInventoryRepository.save(inventory);
//            }
//        }

        // Recompute if opening items changed and challans exist
        if (openingItemsChanged && challanRepository.existsByCustomerId(updated.getId())) {
            // Register hook to trigger async recompute AFTER COMMIT
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    challanService.recomputeAllChallansForCustomer(updated.getId());  // Triggers async here
                }
            });
        }

        return entityToDto(updated);
    }
    
    private void applyInventoryEffects(int customerId , List<CustomerOpeningItem> openingItems , Boolean apply)
    {
        if (apply) {  	
        	
        	System.out.println(openingItems);
        	
        	for(CustomerOpeningItem item : openingItems)
        	{
        		Optional<CustomerInventory> optInventory = customerInventoryRepository
                        .findByCustomerIdAndGoodsItemId(customerId, item.getGoodsItemId());
        		
        		CustomerInventory inventory = optInventory.orElse(new CustomerInventory()); 
        		
        		System.out.println("Initial Delivered : " +item.getInitialDeliveredQty());
        		System.out.println("Initial Received : " +item.getInitialReceivedQty());
        		
        		if(item.getInitialDeliveredQty() > 0)
        		{
        			int newBalance = inventory.getQtyBalance() - item.getInitialDeliveredQty();
        			int newDeliveredQty = inventory.getQtyDelivered() - item.getInitialDeliveredQty();
        			
        			System.out.println("Rollbacked balance : " +inventory.getQtyBalance()+" - "+item.getInitialDeliveredQty()+ " = "+newBalance);
        			System.out.println("Rollbacked Delivered : " +inventory.getQtyDelivered()+" - "+item.getInitialDeliveredQty()+ " = "+newDeliveredQty);
        			
        			inventory.setQtyBalance(newBalance);
        			inventory.setQtyDelivered(newDeliveredQty);
        			
        		}
        		else if (item.getInitialReceivedQty() > 0)
        		{
        			int newBalance = inventory.getQtyBalance() + item.getInitialReceivedQty();
        			int newReceivedQty = inventory.getQtyReceived() - item.getInitialReceivedQty();
        			
        			System.out.println("Rollback balance : " +inventory.getQtyBalance()+" + "+item.getInitialReceivedQty()+ " = "+newBalance);
        			System.out.println("Rollback Received : " +inventory.getQtyReceived()+" - "+item.getInitialReceivedQty()+ " = "+newReceivedQty);
        			
        			inventory.setQtyBalance(newBalance);
        			inventory.setQtyReceived(newReceivedQty);
        			
        		}	
        		
        		customerInventoryRepository.save(inventory);
        	}
        }else {
        	
            for (CustomerOpeningItem item : openingItems) {
                
            	Optional<CustomerInventory> optInventory = customerInventoryRepository
                        .findByCustomerIdAndGoodsItemId(customerId, item.getGoodsItemId());
            	
                CustomerInventory inventory = optInventory.orElse(new CustomerInventory());

                inventory.setCustomerId(customerId);
                inventory.setGoodsItemId(item.getGoodsItemId());
                inventory.setGoodsName(item.getItemName());
              
                System.out.println("Initial Delivered : " +item.getInitialDeliveredQty());
        		System.out.println("Initial Received : " +item.getInitialReceivedQty());

                if(item.getInitialDeliveredQty() > 0)
        		{
        			int newBalance = inventory.getQtyBalance() + item.getInitialDeliveredQty();
        			int newDeliveredQty = inventory.getQtyDelivered() + item.getInitialDeliveredQty();
        			
        			inventory.setQtyBalance(newBalance);
        			inventory.setQtyDelivered(newDeliveredQty);
        			
        			System.out.println("Updated balance : " +inventory.getQtyBalance()+" + "+item.getInitialDeliveredQty()+ " = "+newBalance);
        			System.out.println("Updated Delivered : " +inventory.getQtyDelivered()+" + "+item.getInitialDeliveredQty()+ " = "+newDeliveredQty);
        			
        		}
        		else if (item.getInitialReceivedQty() > 0)
        		{
        			int newBalance = inventory.getQtyBalance() - item.getInitialReceivedQty();
        			int newReceivedQty = inventory.getQtyReceived() + item.getInitialReceivedQty();
        			
        			inventory.setQtyBalance(newBalance);
        			inventory.setQtyReceived(newReceivedQty);
        			
        			System.out.println("Updated balance : " +inventory.getQtyBalance()+" - "+item.getInitialReceivedQty()+ " = "+newBalance);
        			System.out.println("Updated Received : " +inventory.getQtyReceived()+" + "+item.getInitialClosingBalance()+ " = "+newReceivedQty);
        			
        		}	
                
                inventory.setLastUpdated(LocalDateTime.now());
                customerInventoryRepository.save(inventory);
            }
        }
    }

    private boolean openingItemsEqual(List<CustomerOpeningItem> oldItems, List<CustomerOpeningItem> newItems) {
        if (oldItems.size() != newItems.size()) return false;
        // Simple size + content check (you can make it more precise)
        return oldItems.equals(newItems);
    }

    @Override
    public void deleteCustomer(int id) {
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new CustomException("Customer not found with id: " + id,HttpStatus.NOT_FOUND));
        customerRepository.delete(existing);
    }

    @Override
    public Page<CustomerDTO> getCustomersPage(Pageable pageable) {
        return customerRepository.findAll(pageable)
            .map(this::entityToDto);
    }

    @Override
    public Page<CustomerDTO> search(String name, String contactNumber, String email,int page ,int size) {
    	
    	Pageable pageable = PageRequest.of(page, size);
    	
        return customerRepository.search(name, contactNumber, email,pageable).map(this::entityToDto);
           
    }
    
    @Override
    public List<CustomerDTO> searchCustomers(String name, String contactNumber, String email) {
    	
        return customerRepository.search(name, contactNumber, email).stream().map(this::entityToDto).toList();
           
    }
    
    @Override
    public double getCustomersDeposite(int customerId) {
    
    	double openingBalance = customerRepository.findOpeningBalanceById(customerId);
    	
    	if(openingBalance > 0)
    	{
    		return openingBalance;
    	}
    	else
    	{
    		throw new CustomException("Deposite is 0", HttpStatus.NOT_FOUND);
    	}
    }
}
