package com.snowCool.repositories;

import com.snowCool.model.Challan;
import com.snowCool.model.Customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Integer> {
    @Query("SELECT c FROM Customer c WHERE (:name IS NULL OR c.name LIKE %:name%) AND (:contactNumber IS NULL OR c.contactNumber LIKE %:contactNumber%) AND (:email IS NULL OR c.email LIKE %:email%)")
    Page<Customer> search(@Param("name") String name, @Param("contactNumber") String contactNumber, @Param("email") String email,Pageable pageable);
    
    @Query("SELECT c FROM Customer c WHERE c.name = :name")
    Optional<Customer> findByName(String name);
   
    @Query("SELECT COUNT(c.id) FROM Customer c")
    Long getTotalCustomerCount();

    // New: find customers by reminder setting (case-insensitive)
    List<Customer> findByReminderIgnoreCase(String reminder);
    
    @Query("SELECT c FROM Customer c " +
    	       "WHERE (:name IS NULL OR :name = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :name, '%'))) " +
    	       "  AND (:contactNumber IS NULL OR :contactNumber = '' OR c.contactNumber LIKE CONCAT('%', :contactNumber, '%')) " +
    	       "  AND (:email IS NULL OR :email = '' OR LOWER(c.email) LIKE LOWER(CONCAT('%', :email, '%'))) " +
    	       "ORDER BY c.id DESC")  // Recent first (assuming auto-increment ID = newest)
    	List<Customer> search(
    	    @Param("name") String name,
    	    @Param("contactNumber") String contactNumber,
    	    @Param("email") String email
    	);
    
    @Query("SELECT c.openingBalance FROM Customer c WHERE c.id = :customerId")
    Double findOpeningBalanceById(@Param("customerId") int customerId);
    

    @Query(value = """
    	    SELECT COALESCE(initial_closing_balance, 0)
    	    FROM customer_opening_item
    	    WHERE customer_id = :customerId
    	      AND (:goodsItemId IS NULL OR goods_item_id = :goodsItemId)
    	      AND (:itemName IS NULL OR LOWER(item_name) = LOWER(:itemName))
    	    LIMIT 1
    	""", nativeQuery = true)
        Optional<Integer> findOpeningBalanceByCustomerAndItem(
                @Param("customerId") int customerId,
                @Param("goodsItemId") Integer goodsItemId,
                @Param("itemName") String itemName
        );
}

