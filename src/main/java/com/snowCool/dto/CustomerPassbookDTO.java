package com.snowCool.dto;

import java.util.List;

public class CustomerPassbookDTO {
    public Integer customerId;
    public String customerName;

    public int totalDeliveredQty;
    public int totalReceivedQty;
    public int totalReturnedQty;
    public int outstandingQty; // delivered - received - returned

    public List<ChallanEntry> deliveredChallans;
    public List<ChallanEntry> receivedChallans;

    public static class ChallanEntry {
        public Integer challanId;
        public String challanNumber;
        public String date; // string same as db format
        public List<ItemLine> items;
    }

    public static class ItemLine {
        public String itemName;
        public String type; // optional subtype
        public int qty;
    }
}

