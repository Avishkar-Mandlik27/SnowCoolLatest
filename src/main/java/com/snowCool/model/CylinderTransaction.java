package com.snowCool.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "customer_cylinder_tx",
    indexes = {
        @Index(name = "idx_tx_customer", columnList = "customer_id"),
        @Index(name = "idx_tx_challan", columnList = "challan_id"),
        @Index(name = "idx_tx_date", columnList = "transaction_date"),
        @Index(name = "idx_tx_item", columnList = "item_name")
    }
)
public class CylinderTransaction {

//    public enum TransactionType { DELIVERED, RECEIVED, RETURNED, ADJUSTMENT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(optional = true)
    @JoinColumn(name = "challan_id", nullable = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Challan challan;

    @Column(name = "transaction_date", nullable = false)
    private LocalDateTime transactionDate = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private ChallanType transactionType;

    @Column(name = "item_name", nullable = false, length = 255)
    private String itemName;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit", nullable = false, length = 32)
    private String unit = "NOS";

    @Column(name = "created_by", length = 100)
    private String createdBy;

    public CylinderTransaction() {}

    // Getters and setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public Challan getChallan() { return challan; }
    public void setChallan(Challan challan) { this.challan = challan; }
    public LocalDateTime getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDateTime transactionDate) { this.transactionDate = transactionDate; }
    public ChallanType getTransactionType() { return transactionType; }
    public void setTransactionType(ChallanType transactionType) { this.transactionType = transactionType; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
