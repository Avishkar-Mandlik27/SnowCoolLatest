package com.snowCool.controller;

import com.snowCool.dto.CustomerDTO;
import com.snowCool.exception.CustomException;
import com.snowCool.service.CustomerService;
import com.snowCool.util.AccessControlUtil;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.snowCool.config.JwtUtil;
import com.snowCool.repositories.UserRepository;
import com.snowCool.model.User;
import org.springframework.http.MediaType;
import com.snowCool.pdfgenerator.CustomerPassbookPdf;

import java.util.List;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {
    @Autowired
    private CustomerService customerService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired private CustomerPassbookPdf passbookPdf;

    private User extractUser(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new CustomException("Missing or invalid Authorization header" , HttpStatus.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        try {
            String username = jwtUtil.getUsernameFromToken(token);
            User user = userRepository.findByUsername(username);
            if (user == null) throw new CustomException("Invalid token user",HttpStatus.UNAUTHORIZED);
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

//    private boolean isAdmin(User user) {
//        String role = user.getRole();
//        return role != null && "ADMIN".equalsIgnoreCase(role.trim());
//    }
    
    private void assertChallanAccess(User user) {
        if (!AccessControlUtil.hasPermission(user, user.getCanManageCustomer())) {
            throw new CustomException("Access denied: Customer management not permitted",HttpStatus.FORBIDDEN);
        }
    }

    @PostMapping("/save")
    public CustomerDTO createCustomer(@RequestBody CustomerDTO customerDTO,
                                      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
    	 if (!AccessControlUtil.hasPermission(user, user.getCanCreateCustomer())) {
             throw new CustomException("Access denied: challan management not permitted",HttpStatus.FORBIDDEN);
         }
        System.out.println(customerDTO);
        return customerService.createCustomer(customerDTO,user.getUsername());    
    }

    @GetMapping("/getById/{id}")
    public CustomerDTO getCustomerById(@PathVariable int id,
                                       @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return customerService.getCustomerById(id);
    }

    @GetMapping("/getAllCustomers")
    public List<CustomerDTO> getAllCustomers(@RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return customerService.getAllCustomers();
    }

    @GetMapping("/page")
    public Page<CustomerDTO> getCustomersPage(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return customerService.getCustomersPage(PageRequest.of(page, size));
    }

    @PutMapping("/update/{id}")
    public CustomerDTO updateCustomer(@PathVariable int id, @RequestBody CustomerDTO customerDTO,
                                      @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return customerService.updateCustomer(id, customerDTO);
    }

    @DeleteMapping("/deleteById/{id}")
    public void deleteCustomer(@PathVariable int id,
                               @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        customerService.deleteCustomer(id);
    }
    
    @GetMapping("/searchCustomers")
    public List<CustomerDTO> searchCustomers(@RequestParam(required = false) String name,
                                    @RequestParam(required = false) String contactNumber,
                                    @RequestParam(required = false) String email,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size,
                                    @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
    	if (!AccessControlUtil.hasPermission(user, user.getCanManageChallan())) {
            throw new CustomException("Access denied: challan management not permitted",HttpStatus.FORBIDDEN);
        }
        return customerService.searchCustomers(name, contactNumber, email);
    }

    @GetMapping("/search")
    public Page<CustomerDTO> search(@RequestParam(required = false) String name,
                                    @RequestParam(required = false) String contactNumber,
                                    @RequestParam(required = false) String email,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size,
                                    @RequestHeader(value = "Authorization", required = false) String authHeader) {
    	User user = extractUser(authHeader);
        assertChallanAccess(user);
        return customerService.search(name, contactNumber, email,page,size);
    }
    	
    @GetMapping(value = "/{customerId}/passbook.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadPassbook(@PathVariable int customerId,
                                                   @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = extractUser(authHeader);
        assertChallanAccess(user);
        try {
            byte[] bytes = passbookPdf.generate(customerId);
            return ResponseEntity.ok()
                    .header("Content-Disposition", "attachment; filename=passbook-" + customerId + ".pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(bytes);
        } catch (Exception e) {
            throw new CustomException("Failed to generate passbook PDF", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
    
    @GetMapping("/getOpeningBalance/{id}")
    public double getOpeningBalance (int id)
    {
    	return customerService.getCustomersDeposite(id);
    }
}
