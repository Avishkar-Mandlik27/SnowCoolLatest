package com.snowCool.repositories;

import com.snowCool.model.ChallanType;
import com.snowCool.model.CylinderTransaction;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

@Primary
public interface CylinderTransactionRepository extends JpaRepository<CylinderTransaction, Long> {
    // Use nested property names with underscore
    List<CylinderTransaction> findByCustomer_IdOrderByTransactionDateDesc(int customerId);
    List<CylinderTransaction> findByChallan_IdOrderByTransactionDateAsc(int challanId);

     @Query("select ct.transactionType, sum(ct.quantity) from CylinderTransaction ct where ct.customer.id = :customerId group by ct.transactionType")
    List<Object[]> sumByType(@Param("customerId") int customerId);

    @Query("select ct.itemName, sum(ct.quantity) from CylinderTransaction ct where ct.customer.id = :customerId group by ct.itemName")
    List<Object[]> sumByItem(@Param("customerId") int customerId);

    @Query("select ct.itemName, ct.transactionType, sum(ct.quantity) from CylinderTransaction ct where ct.customer.id = :customerId group by ct.itemName, ct.transactionType")
    List<Object[]> sumByItemAndType(@Param("customerId") int customerId);

    @Query("select ct from CylinderTransaction ct where ct.customer.id = :customerId and (:from is null or ct.transactionDate >= :from) and (:to is null or ct.transactionDate <= :to) and (:type is null or ct.transactionType = :type) and (:itemName is null or ct.itemName = :itemName) order by ct.transactionDate desc")
    List<CylinderTransaction> filterForCustomer(@Param("customerId") int customerId,
                                                @Param("from") LocalDateTime from,
                                                @Param("to") LocalDateTime to,
                                                @Param("type") ChallanType type,
                                                @Param("itemName") String itemName);
}
