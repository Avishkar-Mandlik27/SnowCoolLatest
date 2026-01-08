package com.snowCool.serviceImpl;

import com.snowCool.dto.CylinderTransactionDTO;
import com.snowCool.exception.CustomException;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanType;
import com.snowCool.model.Customer;
import com.snowCool.model.CylinderTransaction;
import com.snowCool.model.CustomerInventory;
import com.snowCool.model.GoodsItems;
import com.snowCool.repositories.ChallanRepository;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.repositories.CylinderTransactionRepository;
import com.snowCool.repositories.CustomerInventoryRepository;
import com.snowCool.repositories.GoodsItemsRepository;
import com.snowCool.service.CylinderTransactionService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Service implementation that records and queries cylinder transactions for customers.
 *
 * <p>Responsibilities:
 * - Persist cylinder transactions (delivery, receipt, return) as {@link CylinderTransaction} entities.
 * - Maintain a per-customer per-item outstanding count in {@link CustomerInventory}.
 * - Provide query methods to fetch transaction history by customer or by challan.
 *
 * <p>Behavior details:
 * - Each "record" operation will create a CylinderTransaction row with the provided details
 *   and a transaction date set to now.
 * - Delivery operations increment the outstanding (qtyDelivered) for the given item.
 * - Receipt and Return operations decrement the outstanding; the outstanding is floored at 0
 *   (never becomes negative).
 * - If a {@link GoodsItems} entry for the provided item name does not exist, it will be
 *   created automatically (name matched case-insensitively).
 * - If a {@link CustomerInventory} entry for the customer+goods item does not exist, it will
 *   be created automatically with initial qtyDelivered = 0, then adjusted.
 *
 * <p>Transactions and consistency:
 * - Methods that modify data are annotated with {@link Transactional} to ensure the
 *   transaction and inventory adjustment occur atomically. If any repository operation
 *   fails, the whole operation will roll back.
 *
 * <p>Error handling:
 * - If the provided quantity is <= 0, an {@link IllegalArgumentException} is thrown.
 * - If the referenced customer or challan is not found, an {@link IllegalArgumentException}
 *   is thrown.
 *
 * <p>Mapping:
 * - Returned DTO objects are simple data carriers ({@link CylinderTransactionDTO}) containing
 *   primitive values like ids, quantity, date, and remarks.
 *
 * Example usage (conceptual):
 * - recordDelivery(customerId, challanId, "20Kg Cylinder", 2, "Delivered by Ramesh")
 * - recordReceipt(customerId, challanId, "20Kg Cylinder", 1, "Received from customer")
 * - listByCustomer(customerId, fromDateTime, toDateTime, null, "20Kg Cylinder")
 */
@Service
public class CylinderTransactionServiceImpl implements CylinderTransactionService {

    private final CylinderTransactionRepository txRepo;
    private final CustomerRepository customerRepo;
    private final ChallanRepository challanRepo;
    private final CustomerInventoryRepository inventoryRepo;
    private final GoodsItemsRepository goodsRepo;

    public CylinderTransactionServiceImpl(CylinderTransactionRepository txRepo,
                                          CustomerRepository customerRepo,
                                          ChallanRepository challanRepo,
                                          CustomerInventoryRepository inventoryRepo,
                                          GoodsItemsRepository goodsRepo) {
        this.txRepo = txRepo;
        this.customerRepo = customerRepo;
        this.challanRepo = challanRepo;
        this.inventoryRepo = inventoryRepo;
        this.goodsRepo = goodsRepo;
    }

    /**
     * Record a delivery transaction and update the customer's outstanding inventory.
     *
     * Inputs:
     * - customerId: existing customer id
     * - challanId: existing challan id associated with the delivery
     * - itemName: name of the goods item (case-insensitive match); if missing in DB it will
     *   be created automatically
     * - quantity: positive integer number of items delivered
     * - remarks: optional free-text
     *
     * Effects:
     * - Creates a CylinderTransaction with ChallanType.DELIVERED and saves it.
     * - Increments the customer's outstanding qtyDelivered for that goods item.
     *
     * Exceptions:
     * - IllegalArgumentException if quantity <= 0 or if customer / challan is not found.
     *
     * The operation is transactional: both the transaction row and inventory update succeed
     * or both are rolled back.
     */
    @Transactional
    @Override
    public CylinderTransactionDTO recordDelivery(int customerId, int challanId, String itemName, int quantity, String remarks) {
        CylinderTransactionDTO dto = record(customerId, challanId, itemName, quantity, remarks, ChallanType.DELIVERED);
        adjustOutstanding(customerId, itemName, quantity);
        return dto;
    }

    /**
     * Record a receipt transaction (customer gives back cylinders) and decrement outstanding.
     *
     * This creates a CylinderTransaction with ChallanType.RECEIVED and decrements the
     * outstanding quantity for the given item. Outstanding will never go below zero.
     */
    @Transactional
    @Override
    public CylinderTransactionDTO recordReceipt(int customerId, int challanId, String itemName, int quantity, String remarks) {
        CylinderTransactionDTO dto = record(customerId, challanId, itemName, quantity, remarks, ChallanType.RECEIVED);
        adjustOutstanding(customerId, itemName, -quantity);
        return dto;
    }

    /**
     * Record a return transaction (customer returns cylinders) and decrement outstanding.
     *
     * Semantics are the same as {@link #recordReceipt(int, int, String, int, String)} but
     * recorded with ChallanType.RETURNED.
     */
    @Transactional
    @Override
    public CylinderTransactionDTO recordReturn(int customerId, int challanId, String itemName, int quantity, String remarks) {
        CylinderTransactionDTO dto = record(customerId, challanId, itemName, quantity, remarks, ChallanType.RECEIVED);
        adjustOutstanding(customerId, itemName, -quantity);
        return dto;
    }

    /**
     * Internal helper that adjusts the CustomerInventory record.
     *
     * - Finds or creates the {@link GoodsItems} entry for the item name (case-insensitive).
     * - Finds or creates the {@link CustomerInventory} entry for (customerId, goodsId).
     * - Adds the integer delta to the stored qtyDelivered, and clamps the value to >= 0.
     * - Updates the lastUpdated timestamp and saves the inventory row.
     *
     * This method is package-private and used by the transactional public API methods above.
     */
    private void adjustOutstanding(int customerId, String itemName, int delta) {
        if (itemName == null || itemName.trim().isEmpty()) return;
        String name = itemName.trim();
        GoodsItems goods = goodsRepo.findByNameIgnoreCase(name).orElseGet(() -> {
            GoodsItems g = new GoodsItems();
            g.setName(name);
            return goodsRepo.save(g);
        });
        Integer goodsId = goods.getId();
        CustomerInventory inv = inventoryRepo.findByCustomerIdAndGoodsItemId(customerId, goodsId).orElseGet(() -> {
            CustomerInventory ci = new CustomerInventory();
            ci.setCustomerId(customerId);
            ci.setGoodsItemId(goodsId);
            ci.setQtyDelivered(0);
            return ci;
        });
        int current = inv.getQtyDelivered() == null ? 0 : inv.getQtyDelivered();
        int updated = current + delta;
        if (updated < 0) updated = 0;
        inv.setQtyDelivered(updated);
        inv.setLastUpdated(java.time.LocalDateTime.now());
        inventoryRepo.save(inv);
    }

    /**
     * Internal helper to create and persist a CylinderTransaction entity.
     *
     * Validations:
     * - quantity must be > 0
     * - provided customerId and challanId must exist (otherwise IllegalArgumentException)
     *
     * Returns a DTO representation of the saved transaction.
     */
    private CylinderTransactionDTO record(int customerId, int challanId, String itemName, int quantity, String remarks, ChallanType type) {
        if (quantity <= 0) throw new CustomException("Quantity must be > 0",HttpStatus.BAD_REQUEST);
        Customer customer = customerRepo.findById(customerId).orElseThrow(() -> new CustomException("Customer not found",HttpStatus.NOT_FOUND));
        Challan challan = challanRepo.findById(challanId).orElseThrow(() -> new CustomException("Challan not found",HttpStatus.NOT_FOUND));

        CylinderTransaction tx = new CylinderTransaction();
        tx.setCustomer(customer);
        tx.setChallan(challan);
        tx.setItemName(itemName);
        tx.setQuantity(quantity);
        tx.setUnit("NOS");
        tx.setTransactionType(type);
        tx.setTransactionDate(LocalDateTime.now());
        txRepo.save(tx);

        return toDto(tx);
    }

    /**
     * Query transactions for a customer with optional filters.
     *
     * Parameters:
     * - customerId: id of the customer to filter
     * - from, to: optional date range (LocalDateTime). If either is null the repository
     *   implementation should treat it as unbounded on that side.
     * - type: optional {@link ChallanType} to filter (DELIVERED / RECEIVED / RETURNED)
     * - itemName: optional item name filter (implementation may use LIKE or exact match)
     *
     * Returns a list of DTOs ordered by the repository's filter implementation.
     */
    @Override
    public List<CylinderTransactionDTO> listByCustomer(int customerId, LocalDateTime from, LocalDateTime to, ChallanType type, String itemName) {
        var list = txRepo.filterForCustomer(customerId, from, to, type, itemName);
        return toDtos(list);
    }

    /**
     * Query all transactions associated with a given challan id. Results are ordered by
     * transaction date ascending.
     */
    @Override
    public List<CylinderTransactionDTO> listByChallan(int challanId) {
        var list = txRepo.findByChallan_IdOrderByTransactionDateAsc(challanId);
        return toDtos(list);
    }

    /**
     * Map entity to DTO.
     */
    private CylinderTransactionDTO toDto(CylinderTransaction tx) {
        CylinderTransactionDTO dto = new CylinderTransactionDTO();
        dto.id = tx.getId();
        dto.customerId = tx.getCustomer() != null ? tx.getCustomer().getId() : null;
        dto.challanId = tx.getChallan() != null ? tx.getChallan().getId() : null;
        dto.transactionDate = tx.getTransactionDate();
        dto.transactionType = tx.getTransactionType();
        dto.itemName = tx.getItemName();
        dto.quantity = tx.getQuantity();
        dto.unit = tx.getUnit();
        return dto;
    }

    private List<CylinderTransactionDTO> toDtos(List<CylinderTransaction> list) {
        List<CylinderTransactionDTO> dtos = new ArrayList<>();
        for (CylinderTransaction tx : list) dtos.add(toDto(tx));
        return dtos;
    }
}
