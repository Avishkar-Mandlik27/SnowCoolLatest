package com.snowCool.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "customer_inventory")
public class CustomerInventory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "customer_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Integer customerId;

    @Column(name = "goods_item_id")
    private Integer goodsItemId;
    
    @Column(name = "goods_item_name")
    private String goodsName;
    
    @Column(name = "qty_delivered", nullable = false)
    private Integer qtyDelivered = 0;
    
    @Column(name = "qty_received", nullable = false)
    private Integer qtyReceived = 0;
    
    private Integer qtyBalance = 0;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;

    public CustomerInventory() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getCustomerId() { return customerId; }
    public void setCustomerId(Integer customerId) { this.customerId = customerId; }

    public Integer getGoodsItemId() { return goodsItemId; }
    public void setGoodsItemId(Integer goodsItemId) { this.goodsItemId = goodsItemId; }

    public Integer getQtyDelivered() { return qtyDelivered; }
    public void setQtyDelivered(Integer qtyDelivered) { this.qtyDelivered = qtyDelivered; }
    
    public Integer getQtyReceived() {return qtyReceived;}
	public void setQtyReceived(Integer qtyReceived) {this.qtyReceived = qtyReceived;}

	public Integer getQtyBalance() {return qtyBalance;}
	public void setQtyBalance(Integer qtyBalance) {this.qtyBalance = qtyBalance;}

	public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
    
	public String getGoodsName() {return goodsName;}
	public void setGoodsName(String goodsName) {this.goodsName = goodsName;}

	@Override
	public String toString() {
		return "CustomerInventory [id=" + id + ", customerId=" + customerId + ", goodsItemId=" + goodsItemId
				+ ", qtyDelivered=" + qtyDelivered + ", qtyReceived=" + qtyReceived + ", qtyBalance=" + qtyBalance
				+ ", lastUpdated=" + lastUpdated + "]";
	}
    
    
}
