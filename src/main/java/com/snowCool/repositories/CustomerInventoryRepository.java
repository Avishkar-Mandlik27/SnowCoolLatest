package com.snowCool.repositories;

import com.snowCool.model.CustomerInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerInventoryRepository extends JpaRepository<CustomerInventory, Integer> {
	@Query(value = """
		    SELECT * 
		    FROM customer_inventory 
		    WHERE customer_id = :customerId 
		      AND goods_item_id = :goodsItemId 
		    LIMIT 1
		    """, 
		    nativeQuery = true)
		Optional<CustomerInventory> findByCustomerIdAndGoodsItemId(
		    @Param("customerId") Integer customerId,
		    @Param("goodsItemId") Integer goodsItemId
		);

    Optional<CustomerInventory> findFirstByCustomerIdAndGoodsNameContainingIgnoreCase(
            Integer customerId,
            String goodsName
        );
    
    // Find all inventory rows for a given customer
    List<CustomerInventory> findByCustomerId(Integer customerId);
    
    @Query("SELECT ci FROM CustomerInventory ci " +
            "JOIN GoodsItems gi ON ci.goodsItemId = gi.id " +
            "WHERE ci.customerId = :customerId " +
            "AND LOWER(gi.name) LIKE LOWER(CONCAT('%', :itemName, '%'))")
     CustomerInventory findAllByCustomerIdAndItemNameContainingIgnoreCase(
             @Param("customerId") Integer customerId,
             @Param("itemName") String itemName);
    
    @Query("""
    	    SELECT
    	        ci.goodsName AS productName,
    	        COALESCE(SUM(ci.qtyDelivered), 0) AS totalDelivered,
    	        COALESCE(SUM(ci.qtyReceived), 0) AS totalReceived,
    	        COALESCE(SUM(ci.qtyBalance), 0) AS currentBalance
    	    FROM CustomerInventory ci
    	    GROUP BY ci.goodsName
    	    ORDER BY ci.goodsName ASC
    	""")
    	List<Object[]> getCompleteStockSummaryForAllProducts();
}
