// src/main/java/com/snowCool/model/Customer.java

package com.snowCool.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(
    name = "customer",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = "email", name = "uk_customer_email"),
        @UniqueConstraint(columnNames = "contact_number", name = "uk_customer_contact")
    }
)
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String name;
    private String address;

    @Column(name = "contact_number")
    private String contactNumber;

    private String email;
    private String reminder;
    
    @Column(name = "opening_balance")
    private double openingBalance;

    @OneToMany(mappedBy = "customer", fetch = FetchType.LAZY , cascade = CascadeType.ALL , orphanRemoval = true)
    private List<Challan> challans;

    @OneToMany(mappedBy = "customer", fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CustomerOpeningItem> openingItems = new ArrayList<>();
    
    
    @OneToMany(mappedBy = "customerId",fetch = FetchType.LAZY , cascade = CascadeType.ALL , orphanRemoval = true)
    private List<CustomerInventory> inventoryItems = new ArrayList<CustomerInventory>();
    
    private Boolean isRecomputing = false;
    
    private double runningBalance;
    // Constructors
    public Customer() {}

    public Customer(int id, String name, String address, String contactNumber, String email) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.contactNumber = contactNumber;
        this.email = email;
    }

    // Getters and Setters (unchanged)
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getContactNumber() { return contactNumber; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getReminder() { return reminder; }
    public void setReminder(String reminder) { this.reminder = reminder; }

    public double getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(double openingBalance) { this.openingBalance = openingBalance; }

    public List<Challan> getChallans() { return challans; }
    public void setChallans(List<Challan> challans) { this.challans = challans; }

    public List<CustomerOpeningItem> getOpeningItems() {return openingItems;}
    public void setOpeningItems(List<CustomerOpeningItem> openingItems) {this.openingItems = openingItems;}

    public Boolean getIsRecomputing() {return isRecomputing;}
	public void setIsRecomputing(Boolean isRecomputing) {this.isRecomputing = isRecomputing;}

	public List<CustomerInventory> getInventoryItems() {return inventoryItems;}
	public void setInventoryItems(List<CustomerInventory> inventoryItems) {this.inventoryItems = inventoryItems;}

	public double getRunningBalance() {return runningBalance;}
	public void setRunningBalance(double runningBalance) {this.runningBalance = runningBalance;}

	public Optional<Integer> getOpeningBalanceForItem(Integer goodsItemId, String itemName) {
        return openingItems.stream()
                .filter(oi ->  // 'oi' is the lambda parameter (you define it here)
                    (goodsItemId != null && goodsItemId.equals(oi.getGoodsItemId())) ||
                    (itemName != null && itemName.equalsIgnoreCase(oi.getItemName()))
                )
                .map(CustomerOpeningItem::getInitialClosingBalance)  // or oi.getInitialClosingBalance()
                .findFirst();
    }
    
}