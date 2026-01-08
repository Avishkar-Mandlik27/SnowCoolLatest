package com.snowCool.controller;

import com.snowCool.model.User;
import com.snowCool.repositories.UserRepository;
import com.snowCool.service.UserService;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.snowCool.config.JwtUtil;
import com.snowCool.exception.CustomException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/settings/users")
public class UserSettingsController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private JwtUtil jwtUtil;

    private void requireAdmin(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new CustomException("Missing or invalid Authorization header",HttpStatus.UNAUTHORIZED);
        }
        String token = authHeader.substring(7);
        String username;
        try {
            username = jwtUtil.getUsernameFromToken(token);
            System.out.println(username);
        } catch (Exception e) {
            throw new CustomException("Invalid token",HttpStatus.UNAUTHORIZED);
        }
        User caller = userRepository.findByUsername(username);
        if (caller == null || (caller.getActive() != null && !caller.getActive())) {
            throw new CustomException("Account disabled",HttpStatus.FORBIDDEN);
        }
        if (!"ADMIN".equalsIgnoreCase(caller.getRole())) {
            throw new CustomException("Access denied: only ADMIN",HttpStatus.FORBIDDEN);
        }
    }

    @GetMapping("/getAllUsers")
    public List<User> listUsers(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireAdmin(authHeader);
        return userRepository.findAll();
    }

    @PostMapping("/create")
    public ResponseEntity<?> createOrUpdateUser(
            @RequestBody User user,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        
        requireAdmin(authHeader);

        User existingUser = (user.getId() != null) ? userService.findById(user.getId()) : null;

        if (existingUser != null) {
            // Copy all new fields except ID
            BeanUtils.copyProperties(user, existingUser, "id");
            user = existingUser;
        }

        User saved = userService.saveUser(user);
        return ResponseEntity.ok(saved);
    }


    @PutMapping("/{username}/status")
    public ResponseEntity<?> updateStatus(@PathVariable String username,
                                          @RequestParam boolean active,
                                          @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireAdmin(authHeader);
        User user = userRepository.findByUsername(username);
        if (user == null) throw new CustomException("User not found",HttpStatus.NOT_FOUND);
        user.setActive(active);
        return ResponseEntity.ok(userRepository.save(user).getActive());
    }

    @PutMapping("/{username}/permissions")
    public ResponseEntity<?> updatePermissions(@PathVariable String username,
                                               @RequestBody User permissions,
                                               @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireAdmin(authHeader);
        User user = userRepository.findByUsername(username);
        if (user == null) throw new CustomException("User not found",HttpStatus.NOT_FOUND);
        if (permissions.getCanCreateCustomer() != null) user.setCanCreateCustomer(permissions.getCanCreateCustomer());
        if (permissions.getCanManageGoodsItem() != null) user.setCanManageGoodsItem(permissions.getCanManageGoodsItem());
        if (permissions.getCanManageChallan() != null) user.setCanManageChallan(permissions.getCanManageChallan());
        if (permissions.getCanManageProfile() != null) user.setCanManageProfile(permissions.getCanManageProfile());
        if (permissions.getCanManageSetting() != null) user.setCanManageSetting(permissions.getCanManageSetting());
        return ResponseEntity.ok(userRepository.save(user));
    }
    
        
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Long id, @RequestHeader(value = "Authorization", required = false) String authHeader) {
        
        requireAdmin(authHeader);
        boolean deleted = userService.deleteById(id);
        if (deleted) {
            return ResponseEntity.ok("User with id : "+id+" is deleted.");
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("User not found with id: " + id);
        }
    }
    
    @GetMapping("/getById/{id}")
    public User getUserById(@PathVariable Long id ,  @RequestHeader(value = "Authorization", required = false) String authHeader)
    {
    	requireAdmin(authHeader);
    	
    	User user =  userRepository.findById(id).orElse(null);
   
    	if(user != null)
    	{
    		return user;
    	}
    	else
    	{
    		throw new CustomException("User not found with Id : "+id, HttpStatus.NOT_FOUND);
    	}
    }
}
 