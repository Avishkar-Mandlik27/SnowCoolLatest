package com.snowCool.controller;

import com.snowCool.dto.CylinderTransactionDTO;
import com.snowCool.exception.CustomException;
import com.snowCool.model.User;
import com.snowCool.model.ChallanType;
import com.snowCool.service.CylinderTransactionService;
import com.snowCool.util.AccessControlUtil;
import com.snowCool.config.JwtUtil;
import com.snowCool.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/cylinder-transactions")
public class CylinderTransactionController {

    private final CylinderTransactionService service;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtUtil jwtUtil;

    public CylinderTransactionController(CylinderTransactionService service) {
        this.service = service;
    }

    private User extractUser(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new CustomException("Missing or invalid Authorization header", HttpStatus.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        try {
            String username = jwtUtil.getUsernameFromToken(token);
            User user = userRepository.findByUsername(username);
            if (user == null) throw new CustomException("Invalid token user", HttpStatus.UNAUTHORIZED);
            if (user.getActive() != null && !user.getActive()) {
                throw new CustomException("Account disabled", HttpStatus.FORBIDDEN);
            }
            return user;
        } catch (CustomException e) {
            throw e;
        } catch (Exception ex) {
            throw new CustomException("Invalid token", HttpStatus.UNAUTHORIZED);
        }
    }

    private void requireChallanManagePermission(User user) {
        if (!AccessControlUtil.hasPermission(user, user.getCanManageChallan())) {
            throw new CustomException("Access denied", HttpStatus.FORBIDDEN);
        }
    }

    @PostMapping("/delivered")
    public CylinderTransactionDTO delivered(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                            @RequestParam int customerId,
                                            @RequestParam int challanId,
                                            @RequestParam String itemName,
                                            @RequestParam int quantity,
                                            @RequestParam(required = false) String remarks) {
        User user = extractUser(authHeader);
        requireChallanManagePermission(user);
        return service.recordDelivery(customerId, challanId, itemName, quantity, remarks);
    }

    @PostMapping("/received")
    public CylinderTransactionDTO received(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                           @RequestParam int customerId,
                                           @RequestParam int challanId,
                                           @RequestParam String itemName,
                                           @RequestParam int quantity,
                                           @RequestParam(required = false) String remarks) {
        User user = extractUser(authHeader);
        requireChallanManagePermission(user);
        return service.recordReceipt(customerId, challanId, itemName, quantity, remarks);
    }

    @PostMapping("/returned")
    public CylinderTransactionDTO returned(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                           @RequestParam int customerId,
                                           @RequestParam int challanId,
                                           @RequestParam String itemName,
                                           @RequestParam int quantity,
                                           @RequestParam(required = false) String remarks) {
        User user = extractUser(authHeader);
        requireChallanManagePermission(user);
        return service.recordReturn(customerId, challanId, itemName, quantity, remarks);
    }

    @GetMapping("/customer/{customerId}")
    public List<CylinderTransactionDTO> listByCustomer(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                                       @PathVariable int customerId,
                                                       @RequestParam(required = false) String dateFrom,
                                                       @RequestParam(required = false) String dateTo,
                                                       @RequestParam(required = false) ChallanType type,
                                                       @RequestParam(required = false) String itemName) {
        User user = extractUser(authHeader);
        requireChallanManagePermission(user);
        LocalDateTime from = dateFrom != null ? LocalDateTime.parse(dateFrom) : null;
        LocalDateTime to = dateTo != null ? LocalDateTime.parse(dateTo) : null;
        return service.listByCustomer(customerId, from, to, type, itemName);
    }

    @GetMapping("/challan/{challanId}")
    public List<CylinderTransactionDTO> listByChallan(@RequestHeader(value = "Authorization", required = false) String authHeader,
                                                      @PathVariable int challanId) {
        User user = extractUser(authHeader);
        requireChallanManagePermission(user);
        return service.listByChallan(challanId);
    }
}
