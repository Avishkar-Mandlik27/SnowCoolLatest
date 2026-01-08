-- Snowcool migration: align schema for cylinder transactions + outstanding per customer/item
-- Safe to run multiple times. Review and backup before executing in production.

-- 0) Switch to your database schema (change if different)
USE snowcool;

-- 1) Ensure transaction history table exists (store-only)
CREATE TABLE IF NOT EXISTS customer_cylinder_tx (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  customer_id INT NOT NULL,
  challan_id INT NULL,
  transaction_date DATETIME NOT NULL,
  transaction_type VARCHAR(20) NOT NULL, -- DELIVERED/RECEIVED/RETURNED/ADJUSTMENT
  item_name VARCHAR(255) NOT NULL,
  quantity INT NOT NULL,
  unit VARCHAR(32) DEFAULT 'NOS',
  remarks VARCHAR(500),
  created_by VARCHAR(100),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_tx_customer (customer_id),
  INDEX idx_tx_challan (challan_id),
  INDEX idx_tx_date (transaction_date),
  INDEX idx_tx_item (item_name),
  CONSTRAINT fk_tx_customer FOREIGN KEY (customer_id) REFERENCES customer(id),
  CONSTRAINT fk_tx_challan FOREIGN KEY (challan_id) REFERENCES challan(id)
) ENGINE=InnoDB;

-- 2) Ensure serial numbers are stored as rows (ElementCollection)
CREATE TABLE IF NOT EXISTS challan_item_srno (
  challan_item_id INT NOT NULL,
  sr_no VARCHAR(255) NOT NULL,
  INDEX idx_cis_ci (challan_item_id),
  CONSTRAINT fk_cis_ci FOREIGN KEY (challan_item_id) REFERENCES challan_item(id)
) ENGINE=InnoDB;

-- 3) Ensure goods_items covers all item names referenced anywhere
INSERT IGNORE INTO goods_items(name)
SELECT DISTINCT TRIM(ci.name)
FROM challan_item ci
WHERE ci.name IS NOT NULL AND TRIM(ci.name) <> '';

INSERT IGNORE INTO goods_items(name)
SELECT DISTINCT TRIM(t.item_name)
FROM customer_cylinder_tx t
WHERE t.item_name IS NOT NULL AND TRIM(t.item_name) <> '';

-- 4) Add unique index on customer_inventory(customer_id, goods_item_id)
-- If it already exists, MySQL will throw an error which our runner logs and continues.
ALTER TABLE customer_inventory
  ADD UNIQUE KEY uq_cust_item (customer_id, goods_item_id);

-- 4b) Rename qty_on_loan -> qty_delivered (MySQL 8 RENAME COLUMN; fallback CHANGE COLUMN)
ALTER TABLE customer_inventory RENAME COLUMN qty_on_loan TO qty_delivered;
ALTER TABLE customer_inventory CHANGE COLUMN qty_on_loan qty_delivered INT NOT NULL;

-- 5) Recompute live outstanding per (customer, goods item) from transaction history
INSERT INTO customer_inventory (customer_id, goods_item_id, qty_delivered, last_updated)
SELECT
  t.customer_id,
  g.id AS goods_item_id,
  GREATEST(0, SUM(
    CASE t.transaction_type
      WHEN 'DELIVERED' THEN t.quantity
      WHEN 'RECEIVED' THEN -t.quantity
      WHEN 'RETURNED' THEN -t.quantity
      ELSE 0
    END
  )) AS qty_delivered,
  NOW()
FROM customer_cylinder_tx t
JOIN goods_items g ON g.name = t.item_name
GROUP BY t.customer_id, g.id
ON DUPLICATE KEY UPDATE
  qty_delivered = VALUES(qty_delivered),
  last_updated = VALUES(last_updated);

-- 6) Drop legacy/unused artifacts safely
-- 6a) Remove old sr_no column from challan_item if it still exists (runner will ignore error if it's already absent)
ALTER TABLE challan_item DROP COLUMN sr_no;

-- 6b) Drop old tables not used by current application mappings
-- plural form, not mapped by JPA
DROP TABLE IF EXISTS challan_items;
-- replaced by customer_cylinder_tx
DROP TABLE IF EXISTS challan_transaction;
-- not used anywhere
DROP TABLE IF EXISTS customer_transaction;

-- 7) Optional sanity checks (uncomment to run)
-- SELECT customer_id, challan_id, transaction_type, item_name, quantity, transaction_date
-- FROM customer_cylinder_tx ORDER BY transaction_date DESC LIMIT 50;
--
-- SELECT gi.name AS item, ci.qty_delivered AS outstanding
-- FROM customer_inventory ci
-- JOIN goods_items gi ON gi.id = ci.goods_item_id
-- WHERE ci.customer_id = 101
-- ORDER BY gi.name;
