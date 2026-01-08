package com.snowCool.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "customer_opening_item")
@Data
public class CustomerOpeningItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "goods_item_id")
    private Integer goodsItemId;  // Primary key for matching

    @Column(name = "item_name")
    private String itemName;      // For display & fallback matching

    @Column(name = "type")
    private String type;          // e.g., "Big", "Small", "Regular", "Floron"

    @Column(name = "initial_closing_balance")
    private int initialClosingBalance;  // This is the value to use as opening for first transaction

    // Optional: timestamp when this opening was set
    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "initial_delivered_qty")
    private int initialDeliveredQty = 0;

    @Column(name = "initial_received_qty")
    private int initialReceivedQty = 0;

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public Customer getCustomer() {
		return customer;
	}

	public void setCustomer(Customer customer) {
		this.customer = customer;
	}

	public Integer getGoodsItemId() {
		return goodsItemId;
	}

	public void setGoodsItemId(Integer goodsItemId) {
		this.goodsItemId = goodsItemId;
	}

	public String getItemName() {
		return itemName;
	}

	public void setItemName(String itemName) {
		this.itemName = itemName;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public int getInitialClosingBalance() {
		return initialClosingBalance;
	}

	public void setInitialClosingBalance(int initialClosingBalance) {
		this.initialClosingBalance = initialClosingBalance;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public int getInitialDeliveredQty() {
		return initialDeliveredQty;
	}

	public void setInitialDeliveredQty(int initialDeliveredQty) {
		this.initialDeliveredQty = initialDeliveredQty;
	}

	public int getInitialReceivedQty() {
		return initialReceivedQty;
	}

	public void setInitialReceivedQty(int initialReceivedQty) {
		this.initialReceivedQty = initialReceivedQty;
	}

	@Override
	public String toString() {
		return "CustomerOpeningItem [id=" + id + ", customer=" + customer + ", goodsItemId=" + goodsItemId
				+ ", itemName=" + itemName + ", type=" + type + ", initialClosingBalance=" + initialClosingBalance
				+ ", createdAt=" + createdAt + ", initialDeliveredQty=" + initialDeliveredQty + ", initialReceivedQty="
				+ initialReceivedQty + "]";
	}
    
	
    
}