package com.snowCool.dto;

import java.time.LocalDateTime;

import com.snowCool.model.ChallanType;

public class CylinderTransactionDTO {
    public Long id;
    public Integer customerId;
    public Integer challanId;
    public LocalDateTime transactionDate;
    public ChallanType transactionType;
    public String itemName;
    public int quantity;
    public String unit;
    public String remarks;
}

