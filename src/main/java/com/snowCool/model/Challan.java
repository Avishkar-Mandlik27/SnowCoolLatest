// src/main/java/com/snowCool/model/Challan.java
package com.snowCool.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "challan")
public class Challan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne
    @JoinColumn(name = "customer_id")
//    @OnDelete(action = OnDeleteAction.CASCADE)
    private Customer customer;

    @Column(name = "site_location" , columnDefinition = "TEXT")
    private String siteLocation;

    @Column(name = "vehicle_number")
    private String vehicleNumber;

    @Column(name = "driver_name")
    private String driverName;
    
    @Column(name = "delivered_challan_no")
    private String deliveredChallanNo;

    @Column(name = "driver_phone_no")
    private String driverNumber;

    @Column(name = "transporter")
    private String transporter;

    @Column(name = "challan_number")
    private String challanNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "challan_type")
    private ChallanType challanType;
    
//    // Store received challan numbers in a separate table to avoid JSON parsing issues
//    @ElementCollection(fetch = FetchType.EAGER)
//    @CollectionTable(
//        name = "challan_received_nos",
//        joinColumns = @JoinColumn(name = "challan_id")
//    )
//    @Column(name = "received_no")
//    private List<String> receivedChallanNos = new ArrayList<String>();

    @OneToMany(
    		mappedBy = "challan",
    	    cascade = CascadeType.ALL,
    	    orphanRemoval = true,
    	    fetch = FetchType.EAGER
    	)
    	private List<ChallanItem> items = new ArrayList<ChallanItem>();

    
    @Column(name = "delivery_details", columnDefinition = "TEXT")
    private String deliveryDetails;
    
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "returned_amount", columnDefinition = "TEXT")
    private LinkedList<Double> returnedAmount = new LinkedList<Double>();

    @Column(name = "date")  // String in DB
    private String date;
    
    private String purchaseOrderNo;
    
//    private double deposite;
    
    @Column(name = "delivery_narration", columnDefinition = "TEXT")
    private String depositeNarration;
    
    private String createdBy;

    // Constructors
    public Challan() {}

	// Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public String getSiteLocation() { return siteLocation; }
    public void setSiteLocation(String siteLocation) { this.siteLocation = siteLocation; }
    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getTransporter() { return transporter; }
    public void setTransporter(String transporter) { this.transporter = transporter; }
    public String getChallanNumber() { return challanNumber; }
    public void setChallanNumber(String challanNumber) { this.challanNumber = challanNumber; }
    public ChallanType getChallanType() { return challanType; }
    public void setChallanType(ChallanType challanType) { this.challanType = challanType; }
    public List<ChallanItem> getItems() { return items; }
    public void setItems(List<ChallanItem> items) {
        this.items.clear();
        if (items != null) {
            this.items.addAll(items);
            items.forEach(item -> item.setChallan(this));
        }
    }
    public String getDeliveryDetails() { return deliveryDetails; }
    public void setDeliveryDetails(String deliveryDetails) { this.deliveryDetails = deliveryDetails; }

    public String getDriverNumber() { return driverNumber; }
    public void setDriverNumber(String driverNumber) { this.driverNumber = driverNumber; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

	public String getPurchaseOrderNo() {return purchaseOrderNo;}
	public void setPurchaseOrderNo(String purchaseOrderNo) {this.purchaseOrderNo = purchaseOrderNo;}

//	public double getDeposite() {return deposite;}
//	public void setDeposite(double deposite) {this.deposite = deposite;}

	public String getDepositeNarration() { return depositeNarration;}
	public void setDepositeNarration(String depositeNarration) {this.depositeNarration = depositeNarration;}

	public String getDeliveredChallanNo() {return deliveredChallanNo;}
	public void setDeliveredChallanNo(String deliveredChallanNo) {this.deliveredChallanNo = deliveredChallanNo;}

	

	

	public LinkedList<Double> getReturnedAmount() {
		return returnedAmount;
	}

	public void setReturnedAmount(LinkedList<Double> returnedAmount) {
		this.returnedAmount = returnedAmount;
	}

	
	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	@Override
	public String toString() {
		return "Challan [id=" + id + ", customer=" + customer + ", siteLocation=" + siteLocation + ", vehicleNumber="
				+ vehicleNumber + ", driverName=" + driverName + ", driverNumber=" + driverNumber + ", transporter="
				+ transporter + ", challanNumber=" + challanNumber + ", challanType=" + challanType + ", items=" + items
				+ ", deliveryDetails=" + deliveryDetails + ", date=" + date + ", purchaseOrderNo=" + purchaseOrderNo
				 + ", depositeNarration=" + depositeNarration + "]";
	}
	
}