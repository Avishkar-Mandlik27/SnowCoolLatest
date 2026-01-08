package com.snowCool.repositories;

import com.snowCool.dto.ChallanDTO;
import com.snowCool.dto.PassbookSummaryDTO;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.ChallanType;
import com.snowCool.model.Customer;

import jakarta.transaction.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ChallanRepository extends JpaRepository<Challan, Integer> {
    @Query("SELECT DISTINCT c FROM Challan c LEFT JOIN FETCH c.items")
    List<Challan> findAllWithItems();

//    @Query("SELECT c FROM Challan c LEFT JOIN FETCH c.items WHERE c.id = :id")
//    Challan findByIdWithItems(@Param("id") int id);
    
 // In ChallanRepository
    @Query("SELECT c FROM Challan c LEFT JOIN FETCH c.items WHERE c.id = :id")
    Optional<Challan> findByIdWithItems(@Param("id") Integer id);
    
    
    @Modifying
    @Transactional
    @Query("DELETE FROM ChallanItem ci WHERE ci.challan.id IN :ids")
    int deleteItemsByChallanIds(@Param("ids") List<Integer> ids);

    @Modifying 
    @Transactional
    @Query("DELETE FROM Challan c WHERE c.id IN :ids")
    int deleteChallansByIds(@Param("ids") List<Integer> ids);
    
    @Query("SELECT ch.challanNumber FROM Challan ch " +
 	       "INNER JOIN ch.customer c " +
 	       "WHERE c.id = :id and ch.challanType = 'DELIVERED'")
 	List<String> findChallanByCustomerId(@Param("id") int id);
   
    @Query("SELECT ch.challanNumber FROM Challan ch " +
   	       "INNER JOIN ch.customer c " +
   	       "WHERE c.id IN (:ids) and ch.challanType = 'DELIVERED'")
      List<Challan> findChallanByCustomerIds(@Param("ids") List<Integer> ids);
    
    @Query("SELECT c FROM Challan c LEFT JOIN FETCH c.items WHERE c.challanNumber = :challanNumber")
    Optional<Challan> findChallanByChallanNumberWithItems(@Param("challanNumber") String challanNumber);
    
    @Query("SELECT c FROM Challan c WHERE c.customer.id = :customerId")
    Page<Challan> findByCustomerIdWithDetailsOrderByDateDesc(
            @Param("customerId") Integer customerId,
            Pageable pageable);
    
    @Modifying
    @Query("UPDATE Challan c SET c.returnedAmount = c.returnedAmount + :returnedAmount WHERE c.challanNumber = :deliveredChallanNo AND c.challanType = 'DELIVERED'")
    int updateDeliveryReturnedAmount(@Param("deliveredChallanNo") String deliveredChallanNo,@Param("returnedAmount") double returnedAmount);
 
    Challan findChallanByChallanNumber(@Param("challanNumber") String challanNumber);
    
    List<Challan> findChallansByChallanNumber(@Param("challanNumber") String challanNumber);
 
    @Query("SELECT c FROM Challan c WHERE c.challanNumber = :challanNumber AND c.challanType = 'DELIVERED'")
    Challan findDeliveredChallanByChallanNumber(@Param("challanNumber") String challanNumber);
    
	@Modifying
	@Transactional
	@Query("UPDATE ChallanItem ci " +
	        "SET ci.receivedQty = ci.receivedQty + :qty " +
	        "WHERE ci.id = :itemId " +
	        "  AND ci.receivedQty + :qty <= ci.deliveredQty")
	int incrementReceivedQty( @Param("itemId") int itemId,@Param("qty") int qty);
    
    
	// Keep your existing searchPassbook(...) as it is — perfect for SrNo search

	@Query("SELECT DISTINCT c FROM Challan c " +
		       "WHERE (:name IS NULL OR :name = '' OR LOWER(c.customer.name) LIKE LOWER(CONCAT('%', :name, '%'))) " +
		       "  AND (:contactNumber IS NULL OR :contactNumber = '' OR c.customer.contactNumber LIKE CONCAT('%', :contactNumber, '%')) " +
		       "  AND (:email IS NULL OR :email = '' OR LOWER(c.customer.email) LIKE LOWER(CONCAT('%', :email, '%'))) " +
		       "  AND (:challanType IS NULL OR :challanType = '' OR UPPER(c.challanType) = UPPER(:challanType)) " +
		       "  AND (:fromDate IS NULL OR c.date >= :fromDate) " +
		       "  AND (:toDate IS NULL OR c.date <= :toDate) " +
		       "ORDER BY c.date DESC, c.id DESC")  // ← RECENT FIRST + stable order
		Page<Challan> searchChallans(
		    @Param("name") String name,
		    @Param("contactNumber") String contactNumber,
		    @Param("email") String email,
		    @Param("challanType") String challanType,
		    @Param("fromDate") String fromDate,
		    @Param("toDate") String toDate,
		    Pageable pageable
		);
	
	
    @Query("""
    	    SELECT 
    	        g.name AS productName,
    	        COALESCE(SUM(CASE WHEN c.challanType = 'DELIVERED' THEN ci.deliveredQty ELSE 0 END), 0) AS totalDelivered,
    	        COALESCE(SUM(CASE WHEN c.challanType = 'RECEIVED'  THEN ci.receivedQty  ELSE 0 END), 0) AS totalReceived
    	    FROM GoodsItems g
    	    LEFT JOIN ChallanItem ci ON ci.name = g.name
    	    LEFT JOIN ci.challan c
    	    GROUP BY g.name
    	    ORDER BY g.name ASC
    	    """)
    	List<Object[]> getCompleteStockSummaryForAllProducts();
    	
    	@Query("""
 		       SELECT DISTINCT c 
 		       FROM Challan c
 		       WHERE c.challanType = 'DELIVERED'
 		         AND (:name IS NULL OR :name = '' OR LOWER(c.customer.name) LIKE LOWER(CONCAT('%', :name, '%')))
 		         AND (:contactNumber IS NULL OR :contactNumber = '' OR c.customer.contactNumber LIKE CONCAT('%', :contactNumber, '%'))
 		       ORDER BY c.id DESC
 		       """)
 		Page<Challan> searchDeliveredPassbook(
 		        @Param("name") String name,
 		        @Param("contactNumber") String contactNumber,
 		        Pageable pageable
 		);
    	
    	@Query("""
  		       SELECT DISTINCT c 
  		       FROM Challan c
  		       WHERE c.challanType = 'RECEIVED'
  		         AND (:name IS NULL OR :name = '' OR LOWER(c.customer.name) LIKE LOWER(CONCAT('%', :name, '%')))
  		         AND (:contactNumber IS NULL OR :contactNumber = '' OR c.customer.contactNumber LIKE CONCAT('%', :contactNumber, '%'))
  		       ORDER BY c.id DESC
  		       """)
  		Page<Challan> searchReceivedChallans(
  		        @Param("name") String name,
  		        @Param("contactNumber") String contactNumber,
  		        Pageable pageable
  		);
    	
    	
    	@Query(value = """
    		    SELECT DISTINCT c.*
    		    FROM challan c
    		    INNER JOIN challan_item ci ON ci.challan_id = c.id
    		    WHERE 
    		      ci.sr_no IS NOT NULL
    		      AND ci.sr_no != ''
    		      AND LOWER(ci.sr_no) LIKE LOWER(CONCAT('%', :query, '%'))
    		    ORDER BY c.date DESC, c.id DESC
    		    """, nativeQuery = true)
    		List<Challan> searchBySrNo(@Param("query") String query);
    	
    	
    	@Query("SELECT DISTINCT c FROM Challan c " +
 		       "WHERE " +
 		       "   ( :purchaseOrderNo IS NULL " +
 		       "     OR :purchaseOrderNo = '' " +
 		       "     OR LOWER(c.purchaseOrderNo) LIKE LOWER(CONCAT('%', :purchaseOrderNo, '%')) ) " +
 		       "  AND ( :siteLocation IS NULL " +
 		       "     OR :siteLocation = '' " +
 		       "     OR LOWER(c.siteLocation) LIKE LOWER(CONCAT('%', :siteLocation, '%')) ) " +
 		       "ORDER BY c.date DESC, c.id DESC")  // ← TODAY FIRST + LATEST ID
 		Page<Challan> searchByPoOrSite(
 		    @Param("purchaseOrderNo") String purchaseOrderNo,
 		    @Param("siteLocation") String siteLocation,
 		    Pageable pageable
 		);
    	
    	@Query("SELECT c FROM Challan c " +
    		       "WHERE c.challanType = 'DELIVERED' " +
    		       "  AND (:fromDate IS NULL OR c.date >= :fromDate) " +
    		       "  AND (:toDate IS NULL OR c.date <= :toDate) " +
    		       "ORDER BY c.date DESC")
    		Page<Challan> findDeliveredChallansByDateRange(
    		        @Param("fromDate") String fromDate,
    		        @Param("toDate") String toDate,
    		        Pageable pageable);
    	
    	@Query(
    		    value = """
    		        SELECT DISTINCT c.*
    		        FROM challan c
    		        INNER JOIN customer cust ON c.customer_id = cust.id
    		        WHERE 1 = 1
    		          -- Customer filters
    		          AND (:name IS NULL OR :name = '' OR LOWER(cust.name) LIKE LOWER(CONCAT('%', :name, '%')))
    		          AND (:contactNumber IS NULL OR :contactNumber = '' OR cust.contact_number LIKE CONCAT('%', :contactNumber, '%'))
    		          
    		          -- General challan filters
    		          AND (:poNumber IS NULL OR :poNumber = '' OR LOWER(c.purchase_order_no) LIKE LOWER(CONCAT('%', :poNumber, '%')))
    		          AND (:siteLocation IS NULL OR :siteLocation = '' OR LOWER(c.site_location) LIKE LOWER(CONCAT('%', :siteLocation, '%')))
    		          AND (:fromDate IS NULL OR :fromDate = '' OR c.date >= :fromDate)
    		          AND (:toDate IS NULL OR :toDate = '' OR c.date <= :toDate)
    		          
    		          -- Must have the specific item (itemName filter)
    		          AND (
    		              :itemName IS NULL OR :itemName = ''
    		              OR EXISTS (
    		                  SELECT 1
    		                  FROM challan_item ci
    		                  WHERE ci.challan_id = c.id
    		                    AND LOWER(ci.name) LIKE LOWER(CONCAT('%', TRIM(:itemName), '%'))
    		              )
    		          )
    		          
    		          -- Optional: srNo must belong to one of the matching items
    		          AND (
    		              :srNo IS NULL OR :srNo = ''
    		              OR EXISTS (
    		                  SELECT 1
    		                  FROM challan_item ci
    		                  INNER JOIN challan_item_srno cis ON cis.challan_item_id = ci.id
    		                  WHERE ci.challan_id = c.id
    		                    AND LOWER(ci.name) LIKE LOWER(CONCAT('%', TRIM(:itemName), '%'))  -- only in the selected item
    		                    AND LOWER(cis.sr_no) LIKE LOWER(CONCAT('%', TRIM(:srNo), '%'))
    		              )
    		          )
    		        ORDER BY c.date ASC, c.id ASC
    		        """,
    		    countQuery = """
    		        SELECT COUNT(DISTINCT c.id)
    		        FROM challan c
    		        INNER JOIN customer cust ON c.customer_id = cust.id
    		        WHERE 1 = 1
    		          AND (:name IS NULL OR :name = '' OR LOWER(cust.name) LIKE LOWER(CONCAT('%', :name, '%')))
    		          AND (:contactNumber IS NULL OR :contactNumber = '' OR cust.contact_number LIKE CONCAT('%', :contactNumber, '%'))
    		          AND (:poNumber IS NULL OR :poNumber = '' OR LOWER(c.purchase_order_no) LIKE LOWER(CONCAT('%', :poNumber, '%')))
    		          AND (:siteLocation IS NULL OR :siteLocation = '' OR LOWER(c.site_location) LIKE LOWER(CONCAT('%', :siteLocation, '%')))
    		          AND (:fromDate IS NULL OR :fromDate = '' OR c.date >= :fromDate)
    		          AND (:toDate IS NULL OR :toDate = '' OR c.date <= :toDate)
    		          
    		          AND (
    		              :itemName IS NULL OR :itemName = ''
    		              OR EXISTS (
    		                  SELECT 1
    		                  FROM challan_item ci
    		                  WHERE ci.challan_id = c.id
    		                    AND LOWER(ci.name) LIKE LOWER(CONCAT('%', TRIM(:itemName), '%'))
    		              )
    		          )
    		          
    		          AND (
    		              :srNo IS NULL OR :srNo = ''
    		              OR EXISTS (
    		                  SELECT 1
    		                  FROM challan_item ci
    		                  INNER JOIN challan_item_srno cis ON cis.challan_item_id = ci.id
    		                  WHERE ci.challan_id = c.id
    		                    AND LOWER(ci.name) LIKE LOWER(CONCAT('%', TRIM(:itemName), '%'))
    		                    AND LOWER(cis.sr_no) LIKE LOWER(CONCAT('%', TRIM(:srNo), '%'))
    		              )
    		          )
    		        """,
    		    nativeQuery = true
    		)
    		Page<Challan> searchDeliveredPassbook(
    		    @Param("name") String name,
    		    @Param("contactNumber") String contactNumber,
    		    @Param("srNo") String srNo,
    		    @Param("poNumber") String poNumber,
    		    @Param("siteLocation") String siteLocation,
    		    @Param("itemName") String itemName,
    		    @Param("fromDate") String fromDate,
    		    @Param("toDate") String toDate,
    		    Pageable pageable
    		);
    	
    	@Query("""
    		    SELECT c FROM Challan c 
    		    WHERE (:fromDate IS NULL OR c.date >= :fromDate)
    		      AND (:toDate IS NULL OR c.date <= :toDate)
    		    ORDER BY c.date DESC
    		    """)
    		Page<Challan> findChallansByDateRange(
    		        @Param("fromDate") String fromDate,
    		        @Param("toDate") String toDate,
    		        Pageable pageable);
    	

    	@Query("SELECT c FROM Challan c " +
 		       "  WHERE (:fromDate IS NULL OR c.date >= :fromDate) " +
 		       "  AND (:toDate IS NULL OR c.date <= :toDate) " +
 		       "ORDER BY c.date DESC")
 		Page<Challan> findAllChallansByDateRange(
 		    @Param("fromDate") String fromDate,
 		    @Param("toDate") String toDate,
 		    Pageable pageable
 		);
    	
    	@Query("SELECT c FROM Challan c " +
 		       "WHERE c.challanType = :challanType " +
 		       "ORDER BY c.date DESC, c.id DESC")
 		Page<Challan> findByChallanTypeOrderByDateDesc(
 		    @Param("challanType") ChallanType challanType,
 		    Pageable pageable
 		);
    	
    	@Query("SELECT COUNT(c) FROM Challan c WHERE c.challanType = 'DELIVERED'")
    	long getTotalDeliveredChallansCount();
    	
    	
    	Page<Challan> findByPurchaseOrderNoContainingIgnoreCaseAndChallanType(
    	        String purchaseOrderNo, 
    	        ChallanType challanType, 
    	        Pageable pageable);
    	
    	Page<Challan> findBySiteLocationContainingIgnoreCaseAndChallanType(
    	        String siteLocation,
    	        ChallanType challanType,
    	        Pageable pageable);
    	
    	Page<Challan> findByChallanTypeOrderByDateDescIdDesc(
    		    ChallanType challanType, 
    		    Pageable pageable
    		);
    	
    	@Query("SELECT COUNT(c) FROM Challan c WHERE c.challanType = 'DELIVERED'")
    	Long getDeliveredChallanCount();

    	@Query("SELECT COUNT(c) FROM Challan c WHERE c.challanType = 'RECEIVED'")
    	Long getReceivedChallanCount();

    	@Query("SELECT DISTINCT c FROM Challan c LEFT JOIN FETCH c.items WHERE c.customer.id = :customerId AND c.challanType = :type ORDER BY c.id ASC")
        List<Challan> findByCustomerIdAndTypeWithItems(@Param("customerId") Integer customerId, @Param("type") ChallanType type);

    	@Query("SELECT c FROM Challan c " +
 		       "LEFT JOIN FETCH c.items " +
 		       "WHERE c.customer.id = :customerId " +
 		       "  AND (:fromDate IS NULL OR c.date >= :fromDate) " +
 		       "  AND (:toDate IS NULL OR c.date <= :toDate) " +
 		       "ORDER BY c.date ASC, c.id ASC")
 		Page<Challan> findByCustomerIdAndDateBetween(
 		        @Param("customerId") int customerId,
 		        @Param("fromDate") String fromDate,
 		        @Param("toDate") String toDate,
 		        Pageable pageable);
    	
    	@Query("SELECT ch FROM Challan ch " +
 		       "LEFT JOIN FETCH ch.items " +
 		       "WHERE ch.customer.id = :customerId " +
 		       "ORDER BY ch.date ASC")
 		List<Challan> findByCustomerIdAndDateRangeWithItems(
 		        @Param("customerId") Integer customerId);
    	
    	@Query("SELECT c FROM Challan c WHERE c.challanNumber = :number AND c.challanType = :type")
    	Optional<Challan> findByChallanNumberAndChallanType(
    	        @Param("number") String number,
    	        @Param("type") ChallanType type); 
    	
    	
    	List<Challan> findAllByDeliveredChallanNo(String deliveredChallanNo);
    	
    	@Query("SELECT c FROM Challan c " +
    		       "WHERE c.challanType = 'DELIVERED' " +
    		       " AND (:fromDate IS NULL OR c.date >= :fromDate) " +
    		       " AND (:toDate   IS NULL OR c.date <= :toDate) " +
    		       "ORDER BY c.date DESC")
    		List<Challan> findAllDeliveredChallansByDateRange(
    		    @Param("fromDate") String fromDate,
    		    @Param("toDate")   String toDate);
    	
    	@Query(value = """
    		    SELECT 
    		        ci.name AS product_name,
    		        ci.opening_balance
    		    FROM challan_item ci
    		    JOIN challan c ON ci.challan_id = c.id
    		    WHERE c.customer_id = :customerId
    		      AND (:fromDate IS NULL OR c.date >= :fromDate)
    		      AND (:toDate IS NULL OR c.date <= :toDate)
    		      AND ci.id = (
    		        SELECT ci_earliest.id
    		        FROM challan_item ci_earliest
    		        JOIN challan c_earliest ON ci_earliest.challan_id = c_earliest.id
    		        WHERE c_earliest.customer_id = :customerId
    		          AND ci_earliest.name = ci.name
    		          AND (:fromDate IS NULL OR c_earliest.date >= :fromDate)
    		          AND (:toDate IS NULL OR c_earliest.date <= :toDate)
    		        ORDER BY c_earliest.date ASC, c_earliest.id ASC
    		        LIMIT 1
    		      )
    		    ORDER BY ci.name
    		    """, nativeQuery = true)
    		List<Object[]> getOpeningBalancesByCustomer(
    		    @Param("customerId") Integer customerId,
    		    @Param("fromDate") String fromDate,
    		    @Param("toDate") String toDate
    		);
    		
    		@Query(value = """
    			    SELECT 
    			        ci.name AS product_name,
    			        ci.closing_balance
    			    FROM challan_item ci
    			    JOIN challan c ON ci.challan_id = c.id
    			    WHERE c.customer_id = :customerId
    			      AND (:fromDate IS NULL OR c.date >= :fromDate)
    			      AND (:toDate IS NULL OR c.date <= :toDate)
    			      AND ci.id = (
    			        SELECT ci_latest.id
    			        FROM challan_item ci_latest
    			        JOIN challan c_latest ON ci_latest.challan_id = c_latest.id
    			        WHERE c_latest.customer_id = :customerId
    			          AND ci_latest.name = ci.name
    			          AND (:fromDate IS NULL OR c_latest.date >= :fromDate)
    			          AND (:toDate IS NULL OR c_latest.date <= :toDate)
    			        ORDER BY c_latest.date DESC, c_latest.id DESC
    			        LIMIT 1
    			      )
    			    ORDER BY ci.name
    			    """, nativeQuery = true)
    			List<Object[]> getClosingBalancesWithProductName(
    			    @Param("customerId") Integer customerId,
    			    @Param("fromDate") String fromDate,
    			    @Param("toDate") String toDate
    			);
    	
    			@Query(value = """
    				    SELECT ci.closing_balance
    				    FROM challan_item ci
    				    INNER JOIN challan c ON ci.challan_id = c.id
    				    WHERE c.customer_id = :customerId
    				      AND LOWER(ci.name) = LOWER(:itemName)
    				      AND (
    				        c.date < :challanDate
    				        OR 
    				        (c.date = :challanDate AND c.id < :currentChallanId)
    				      )
    				    ORDER BY c.date DESC, c.id DESC, ci.id DESC
    				    LIMIT 1
    				    """,
    				    nativeQuery = true
    				)
    				Optional<Integer> findLatestClosingBalanceBeforeThisChallan(
    				    @Param("customerId") Integer customerId,
    				    @Param("itemName") String itemName,
    				    @Param("challanDate") String challanDate,
    				    @Param("currentChallanId") Integer currentChallanId
    				);
    			
    			@Query(value = """
    				    SELECT c.*
    				    FROM challan c
    				    WHERE c.customer_id = :customerId
    				      AND (
    				        c.date > :insertedDate
    				        OR (c.date = :insertedDate AND c.id > :insertedId)
    				      )
    				    ORDER BY c.date ASC, c.id ASC
    				    FOR UPDATE
    				    """, nativeQuery = true)
    				List<Challan> findFutureChallansForUpdate(
    				    @Param("customerId") Integer customerId,
    				    @Param("insertedDate") String insertedDate,
    				    @Param("insertedId") Integer insertedId
    				);
    		
    			@Query(value = """
    				    SELECT c.*
    				    FROM challan c
    				    WHERE c.customer_id = :customerId
    				      AND c.date > :date
    				    ORDER BY c.date ASC, c.id ASC
    				    """, nativeQuery = true)
    				List<Challan> findByCustomerIdAndDateGreaterThanOrderByDateAscIdAsc(
    				    @Param("customerId") Integer customerId,
    				    @Param("date") String date
    				);
    			
    			long countByCustomerId(Integer customerId);
    			
    			@Query(value = """
    				    SELECT DISTINCT c.*
    				    FROM challan c
    				    INNER JOIN challan_item ci ON ci.challan_id = c.id
    				    WHERE c.customer_id = :customerId
    				      AND LOWER(ci.name) = LOWER(:itemName)
    				    ORDER BY c.date ASC, c.id ASC
    				    """, nativeQuery = true)
    				List<Challan> findChallansByCustomerAndSpecificItem(
    				    @Param("customerId") Integer customerId,
    				    @Param("itemName") String itemName
    				);
    			
    			@Query("SELECT c FROM Challan c WHERE c.customer.id = :customerId ORDER BY c.date ASC, c.id ASC")
    			List<Challan> findAllByCustomerIdOrderByDateAscIdAsc(@Param("customerId") Integer customerId);
    			
    			boolean existsByCustomerId(Integer customerId);
    			
    			
}