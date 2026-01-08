package com.snowCool.dto;

import java.util.List;

public class CustomerTransactionSummaryDTO {
    public Integer customerId;
    public int deliveredQtyTotal;
    public int receivedQtyTotal;
    public int returnedQtyTotal;
    public int netQty;

    public List<ItemBreakdown> perItem;

    public static class ItemBreakdown {
        public String itemName;
        public int delivered;
        public int received;
        public int returned;
        public int net;
    }
}

