# CylinderTransactionServiceImpl

This document explains how the `CylinderTransactionServiceImpl` class works, what its responsibilities are, how it updates state, and how to use it safely.

- The service uses a read-modify-write pattern for inventory:
  - find or create `GoodsItems` by name
  - find or create `CustomerInventory` for (customerId, goodsItemId)
  - compute `updated = max(0, currentQty + delta)` and save

- All write operations are annotated `@Transactional` so transaction row + inventory update are atomic within a DB transaction.

- Unit used: `NOS` (set by service when creating transaction entities).

---

## 4) Known risk: concurrency and lost updates

Problem: concurrent requests that both read `CustomerInventory`, compute a new value, and save may overwrite each other's updates (classic lost update). For example:

- Thread A reads qty = 5, intends +3 -> writes 8
- Thread B reads qty = 5, intends +2 -> writes 7
- Final qty may be 7 (lost A's +3)

Recommended options (sorted):

1. Atomic DB update (recommended): Use a repository `@Modifying` query to update qty using a single SQL statement with `GREATEST`/`coalesce` to clamp at 0. This avoids the read-modify-write race.

2. Optimistic locking: add a `@Version` column to `CustomerInventory` and retry on `OptimisticLockingFailureException`.

3. Pessimistic locking: use a `SELECT ... FOR UPDATE` when reading inventory (requires transaction and may reduce throughput).

Example JPA repository method for option (1):

// Add these imports inside the repository file:
// import org.springframework.data.jpa.repository.Modifying;
// import org.springframework.data.jpa.repository.Query;
// import org.springframework.transaction.annotation.Transactional;
// import org.springframework.data.repository.query.Param;
## Overview
@Transactional
`CylinderTransactionServiceImpl` is the service layer implementation that records cylinder transactions for customers and maintains a per-customer per-item outstanding inventory count. It persists `CylinderTransaction` entities (deliveries, receipts, returns) and keeps `CustomerInventory.qtyDelivered` updated.
int incrementQtyDelivered(@Param("cid") Integer customerId, @Param("gid") Integer goodsItemId, @Param("delta") int delta, @Param("now") java.time.LocalDateTime now);

Notes:
- The method returns the number of rows updated. If it returns 0, no existing inventory row matched (you can then insert one and re-run the update or insert with initial value).
## Responsibilities

- Persist cylinder transactions (DELIVERED, RECEIVED, RETURNED).
- Maintain `CustomerInventory` records for the outstanding quantity of each goods item per customer.
- Provide query methods to list transactions by customer or by challan.
- Ensure `GoodsItems` exists and get goodsId.
- `recordDelivery(int customerId, int challanId, String itemName, int quantity, String remarks)`
  - Creates a `CylinderTransaction` with type `DELIVERED` and increments the customer's outstanding (`qtyDelivered`) by `quantity`.
  - Transactional: both the transaction row and inventory update are performed in the same database transaction.
- If `updated == 0`, insert initial `CustomerInventory` with safe initial qty (for delta >= 0 use `delta`, for delta < 0 use 0) and/or retry the increment once.
- `recordReceipt(int customerId, int challanId, String itemName, int quantity, String remarks)`
  - Creates a `CylinderTransaction` with type `RECEIVED` and decrements the customer's outstanding by `quantity` (floored at 0).
- `recordReturn(int customerId, int challanId, String itemName, int quantity, String remarks)`
  - Same as `recordReceipt` but uses type `RETURNED`.
## 5) Suggested concrete changes (developer tasks)
- `listByCustomer(int customerId, LocalDateTime from, LocalDateTime to, TransactionType type, String itemName)`
  - Returns a list of `CylinderTransactionDTO` filtered for the customer and optional filters.
- `listByChallan(int challanId)`
  - Returns transactions associated with the given challan, ordered by transaction date (ascending).
## Internal behavior details
- When recording a transaction the `record(...)` helper validates inputs:
  - `quantity` must be > 0 (otherwise `IllegalArgumentException`).
  - `customerId` and `challanId` must exist (otherwise `IllegalArgumentException`).
  - Sets `unit` to "NOS" and `transactionDate` to `LocalDateTime.now()`.
- Add a concurrency test simulating multiple threads updating the same customer+item and assert final value.
- `adjustOutstanding(customerId, itemName, delta)` does the inventory update:
  - If `itemName` is empty/null, it is ignored (no inventory update).
  - Finds `GoodsItems` by case-insensitive name; if missing, a new `GoodsItems` row is created.
  - Finds `CustomerInventory` for (customerId, goodsId); if missing, a new row is created with `qtyDelivered = 0`.
## Transactions and consistency
- All modification methods are `@Transactional`. If saving the transaction or inventory fails, the operation will roll-back.

## DTO mapping

1) Integration test: recordDelivery increments qty
- Setup: create Customer (id=1) and Challan (id=10), ensure no CustomerInventory for goods "14Kg" exists.
- Call: recordDelivery(1, 10, "14Kg", 3, "test")
- `toDto(CylinderTransaction)` returns a lightweight `CylinderTransactionDTO` with fields: id, customerId, challanId, transactionDate, transactionType, itemName, quantity, unit, remarks.
- Call: recordReceipt(..., 3, ...)
- Assert: qtyDelivered == 0 (not negative)

## Error conditions
- Call recordDelivery(..., 0, ...) and assert `IllegalArgumentException` thrown.

4) Concurrency test (fuzzy):
- Start inventory qty = 0.
- `IllegalArgumentException` thrown when:
  - `quantity <= 0`.
  - `customerId` or `challanId` does not exist.
- Inventory updates silently ignore blank `itemName`.
- If inventory adjustments are expected to go negative for business reasons (e.g. credit system), modify the clamp behavior.
- Multiple concurrent deliveries/receipts for the same customer+item may cause race conditions at DB level unless the repository uses optimistic/pessimistic locking. Consider adding appropriate locking or perform inventory update via a dedicated SQL statement (e.g. `UPDATE ... SET qtyDelivered = GREATEST(0, qtyDelivered + :delta)`) to avoid lost updates.
- The service auto-creates `GoodsItems` rows. If you prefer a stricter data model, validate `itemName` against allowed goods and fail if not present.

---

## 7) Example code snippets a developer can copy-paste
## Examples (conceptual)
// ...existing repository code...
- Deliver 3 cylinders:
  - `recordDelivery(100, 200, "14Kg Cylinder", 3, "Delivered at site A")` -> creates a DELIVERED tx and increases outstanding by 3.
@Modifying
@Transactional
@Query("UPDATE CustomerInventory c SET c.qtyDelivered = CASE WHEN (COALESCE(c.qtyDelivered,0) + :delta) < 0 THEN 0 ELSE (COALESCE(c.qtyDelivered,0) + :delta) END, c.lastUpdated = :now WHERE c.customerId = :cid AND c.goodsItemId = :gid")
- Customer returns 1 cylinder:
  - `recordReturn(100, 201, "14Kg Cylinder", 1, "Returned by customer")` -> creates RETURNED tx and decreases outstanding by 1.
- Query last month deliveries for a customer:
  - `listByCustomer(100, startOfMonth, endOfMonth, TransactionType.DELIVERED, null)`
## Suggested tests

int updated = inventoryRepo.incrementQtyDelivered(customerId, goodsId, delta, LocalDateTime.now());
if (updated == 0) {
- Record delivery then query inventory to ensure `qtyDelivered` increased.
- Record receipt/return ensure `qtyDelivered` decreases and never becomes negative.
- Attempt to record with quantity 0 or negative and assert `IllegalArgumentException`.
- Concurrency test: multiple threads recording deliveries/receipts and assert final `qtyDelivered` correctness.
    ci.setCustomerId(customerId);
    ci.setGoodsItemId(goodsId);
    ci.setQtyDelivered(Math.max(0, delta));
    ci.setLastUpdated(LocalDateTime.now());
- Add integration tests for the service that run against an in-memory DB (H2).
- Consider moving inventory adjustments into a repository-level `incrementQtyDelivered(customerId, goodsId, delta)` atomic SQL method.
- Add validation or canonicalization of `itemName` (trim, normalize unicode) before matching/creating `GoodsItems`.

- [ ] Implement `incrementQtyDelivered(...)` repository method.
- [ ] Update `CylinderTransactionServiceImpl.adjustOutstanding(...)` to use the atomic method and handle the row-not-found case.
- [ ] Add integration tests covering the main flows and concurrency.
- [ ] Run `mvn -DskipTests=false test` locally and ensure green.
- [ ] Add logging for important events (transaction save, inventory update result).
- [ ] Update README or developer docs to reference this file.
Generated from implementation in `com.snowCool.serviceImpl.CylinderTransactionServiceImpl`.


