package com.example.bake_boss_backend.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.bake_boss_backend.dto.MonthlySaleDTO;
import com.example.bake_boss_backend.dto.MonthlySrSaleDTO;
import com.example.bake_boss_backend.dto.ProductRetailerDTO;
import com.example.bake_boss_backend.dto.RetailerDetailsDTO;
import com.example.bake_boss_backend.dto.SingleRetailerBalanceDTO;
import com.example.bake_boss_backend.dto.SupplierDetailsDTO;
import com.example.bake_boss_backend.dto.TransportDetailsDTO;
import com.example.bake_boss_backend.entity.ProductStock;

import jakarta.transaction.Transactional;

public interface ProductStockrepository extends JpaRepository<ProductStock, Long> {

    Optional<ProductStock> findTopByCategoryAndProductNameAndUsernameOrderByProductIdDesc(String category,
            String productName, String username);

    @Query("""
            SELECT COALESCE(SUM(
                CASE
                    WHEN LOWER(ps.status) IN ('stored', 'transfer-in') THEN ps.productQty
                    WHEN LOWER(ps.status) IN ('sold', 'transfer-out') THEN -ps.productQty
                    ELSE 0
                END
            ), 0)
            FROM ProductStock ps
            WHERE ps.username = :username
              AND ps.warehouse = :warehouse
              AND ps.category = :category
              AND ps.productName = :productName
            """)
    Double getWarehouseProductBalance(
            @Param("username") String username,
            @Param("warehouse") String warehouse,
            @Param("category") String category,
            @Param("productName") String productName);

    // @Query("SELECT ps FROM ProductStock ps WHERE ps.username=:username AND
    // ps.productId IN " +
    // "(SELECT MAX(ps2.productId) FROM ProductStock ps2 GROUP BY ps2.productName)")
    // List<ProductStock>
    // findLatestProductStockForEachProductName(@Param("username") String username);

    // @Query(value = """
    // SELECT ps.*
    // FROM product_stock ps
    // JOIN (
    // SELECT category, product_name,
    // MAX(date) AS max_date
    // FROM product_stock
    // WHERE username = :username
    // GROUP BY category, product_name
    // ) d
    // ON ps.product_name = d.product_name
    // AND ps.date = d.max_date
    // WHERE ps.username = :username
    // AND ps.product_id = (
    // SELECT MAX(ps2.product_id)
    // FROM product_stock ps2
    // WHERE ps2.category = ps.category
    // AND ps2.product_name = ps.product_name
    // AND ps2.date = ps.date
    // AND ps2.username = :username
    // )
    // """, nativeQuery = true)
    // List<ProductStock>
    // findLatestProductStockForEachProductName(@Param("username") String username);
    @Query(value = """
            SELECT ps.*
            FROM product_stock ps
            JOIN (
                SELECT category,
                       product_name,
                       MAX(date) AS max_date
                FROM product_stock
                WHERE username = :username
                GROUP BY category, product_name
            ) d
            ON ps.category = d.category
            AND ps.product_name = d.product_name
            AND ps.date = d.max_date
            WHERE ps.username = :username
            AND ps.product_id = (
                SELECT MAX(ps2.product_id)
                FROM product_stock ps2
                WHERE ps2.category = ps.category
                  AND ps2.product_name = ps.product_name
                  AND ps2.date = ps.date
                  AND ps2.username = :username
            )
            """, nativeQuery = true)
    List<ProductStock> findLatestProductStockForEachProductName(@Param("username") String username);

    @Query("""
                SELECT ps
                FROM ProductStock ps
                WHERE ps.username = :username
                  AND ps.date = :date
                  AND ps.productId IN (
                      SELECT MAX(ps2.productId)
                      FROM ProductStock ps2
                      WHERE ps2.username = :username
                        AND ps2.date = :date
                      GROUP BY ps2.productName
                  )
            """)
    List<ProductStock> findLatestProductStockForEachProductNameByDate(
            @Param("username") String username,
            @Param("date") LocalDate date);

    Optional<ProductStock> findByProductId(Long productId);

    List<ProductStock> findByUsernameAndInvoiceNo(String username, String invoiceNo);

    @Query("""
                SELECT new com.example.bake_boss_backend.dto.ProductRetailerDTO(
                    ps.date,
                    r.category,
                    r.salesPerson,
                    ps.customer,
                    ps.note,
                    ps.productName,
                    ps.invoiceNo,
                    ps.transport,
                    ps.truckNo,
                    ps.rent,
                    ps.costPrice,
                    ps.dpRate,
                    ps.productQty,
                    ps.productId
                )
                FROM ProductStock ps
                JOIN RetailerInfo r ON ps.customer = r.retailerName
                WHERE ps.status = 'sold'
                  AND YEAR(ps.date) = :year
                  AND MONTH(ps.date) = :month
                  AND ps.username = :username
                ORDER BY ps.date
            """)
    List<ProductRetailerDTO> findProductWithRetailerDetails(
            @Param("year") int year,
            @Param("month") int month,
            @Param("username") String username);

    // @Query(value = """
    // SELECT
    // ps.warehouse,
    // ps.category,
    // ps.product_name,

    // COALESCE((
    // SELECT ps2.remaining_qty
    // FROM product_stock ps2
    // WHERE ps2.username = :username
    // AND ps2.warehouse = ps.warehouse
    // AND ps2.category = ps.category
    // AND ps2.product_name = ps.product_name
    // AND ps2.date < :date
    // ORDER BY ps2.date DESC, ps2.product_id DESC
    // LIMIT 1
    // ), 0) AS previousQty,

    // COALESCE(SUM(
    // CASE
    // WHEN ps.date = :date
    // AND ps.status = 'stored'
    // THEN ps.product_qty
    // ELSE 0
    // END
    // ), 0) AS todayEntryQty,

    // COALESCE(SUM(
    // CASE
    // WHEN ps.date = :date
    // AND ps.status = 'sold'
    // THEN ps.product_qty
    // ELSE 0
    // END
    // ), 0) AS todaySaleQty,

    // COALESCE((
    // SELECT ps3.cost_price
    // FROM product_stock ps3
    // WHERE ps3.username = :username
    // AND ps3.warehouse = ps.warehouse
    // AND ps3.category = ps.category
    // AND ps3.product_name = ps.product_name
    // ORDER BY ps3.date DESC, ps3.product_id DESC
    // LIMIT 1
    // ), 0) AS costPrice

    // FROM product_stock ps
    // WHERE ps.username = :username
    // GROUP BY
    // ps.warehouse,
    // ps.category,
    // ps.product_name
    // ORDER BY
    // ps.category,
    // ps.product_name;
    // """, nativeQuery = true)
    // List<Object[]> getWarehouseDailyStock(
    // @Param("username") String username,
    // @Param("date") LocalDate date);

    // solution without remaining_qty
    @Query(value = """
                                    SELECT
                                        ps.warehouse,
                                        ps.category,
                                        ps.product_name,

                                        COALESCE(SUM(
                                            CASE
                                                WHEN ps.date < :date AND ps.status = 'stored'
                                                    THEN ps.product_qty
                                                WHEN ps.date < :date AND ps.status = 'sold'
                                                    THEN -ps.product_qty
                                                WHEN ps.date < :date AND ps.status = 'transfer-in'
                                                    THEN ps.product_qty
                                                WHEN ps.date < :date AND ps.status = 'transfer-out'
                                                    THEN -ps.product_qty
                                                ELSE 0
                                            END
                                        ),0) AS previousQty,

                                        COALESCE(SUM(
                                            CASE
                                                WHEN ps.date = :date
                                                 AND ps.status = 'stored'
                                                    THEN ps.product_qty
                                                ELSE 0
                                            END
                                        ),0) AS todayEntryQty,

                                        COALESCE(SUM(
                                            CASE
                                                WHEN ps.date = :date
                                                 AND ps.status = 'sold'
                                                    THEN ps.product_qty
                                                ELSE 0
                                            END
                                        ),0) AS todaySaleQty,

                                        COALESCE(SUM(
                                            CASE
                                                WHEN ps.date = :date
                                                 AND ps.status = 'transfer-in'
                                                    THEN ps.product_qty
                                                ELSE 0
                                            END
                                        ),0) AS todayTransferInQty,

                                        COALESCE(SUM(
                                            CASE
                                                WHEN ps.date = :date
                                                 AND ps.status = 'transfer-out'
                                                    THEN ps.product_qty
                                                ELSE 0
                                            END
                                        ),0) AS todayTransferOutQty,

                                        COALESCE((
                SELECT ps2.cost_price
                FROM product_stock ps2
                WHERE ps2.username = ps.username
                  AND ps2.warehouse = ps.warehouse
                  AND ps2.category = ps.category
                  AND ps2.product_name = ps.product_name
                  AND ps2.cost_price IS NOT NULL
                ORDER BY ps2.date DESC, ps2.product_id DESC
                LIMIT 1
            ), 0) AS costPrice

                                    FROM product_stock ps
                                    WHERE ps.username = :username
                                    GROUP BY
                                        ps.warehouse,
                                        ps.category,
                                        ps.product_name
                                    ORDER BY
                                        ps.category,
                                        ps.product_name
                                    """, nativeQuery = true)
    List<Object[]> getWarehouseDailyStock(
            @Param("username") String username,
            @Param("date") LocalDate date);

    @Query("""
                SELECT new com.example.bake_boss_backend.dto.ProductRetailerDTO(
                    ps.date,
                    r.category,
                    r.salesPerson,
                    ps.customer,
                    ps.note,
                    ps.productName,
                    ps.invoiceNo,
                    ps.transport,
                    ps.truckNo,
                    ps.rent,
                    ps.costPrice,
                    ps.dpRate,
                    ps.productQty,
                    ps.productId
                )
                FROM ProductStock ps
                JOIN RetailerInfo r ON ps.customer = r.retailerName
                WHERE ps.status = 'sold'AND ps.date BETWEEN :startDate AND :endDate AND ps.username = :username ORDER BY ps.date, ps.customer

            """)
    List<ProductRetailerDTO> findDatewiseSoldProductByUsername(
            LocalDate startDate, LocalDate endDate, String username

    );

    @Query("SELECT ps FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :username AND ps.status='sold' AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month ORDER BY ps.date")
    List<ProductStock> findProductBySalesPerson(@Param("year") int year, @Param("month") int month,
            @Param("username") String username);

    @Query("SELECT ps FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :username AND ps.status='sold' AND ps.date BETWEEN :startDate AND :endDate ORDER BY ps.date")
    List<ProductStock> findDatewiseProductBySalesPerson(String username, LocalDate startDate, LocalDate endDate);

    @Query("SELECT ps FROM ProductStock ps WHERE ps.status='stored' AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month AND ps.username=:username ORDER BY ps.supplier, ps.productName, ps.date")
    List<ProductStock> findProductByUsername(@Param("year") int year, @Param("month") int month,
            @Param("username") String username);

    @Query("SELECT ps FROM ProductStock ps WHERE ps.status='stored' AND  ps.username=:username AND ps.date BETWEEN :startDate AND :endDate ORDER BY ps.supplier, ps.productName, ps.date")
    List<ProductStock> findDatewiseProductByUsername(String username, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT ps FROM ProductStock ps
            WHERE ps.username = :username
              AND YEAR(ps.date) = :year
              AND MONTH(ps.date) = :month
              AND LOWER(ps.note) LIKE '%transfer%'
            ORDER BY ps.date, ps.productId
            """)
    List<ProductStock> findMonthlyTransferProductStock(
            @Param("username") String username,
            @Param("year") int year,
            @Param("month") int month);

    @Query("""
            SELECT ps FROM ProductStock ps
            WHERE ps.username = :username
              AND ps.date BETWEEN :startDate AND :endDate
              AND LOWER(ps.note) LIKE '%transfer%'
            ORDER BY ps.date, ps.productId
            """)
    List<ProductStock> findDatewiseTransferProductStock(
            @Param("username") String username,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    List<ProductStock> findByUsernameAndProductName(String username, String oldItemName);

    @Query("SELECT ps.supplier, SUM(ps.purchasePrice * ps.productQty) " +
            "FROM ProductStock ps WHERE ps.username = :username AND ps.status='stored' AND ps.supplier!='opening' GROUP BY ps.supplier")
    List<Object[]> findTotalProductCostGroupedBySupplierAndUsername(String username);

    @Query("SELECT ps.transport, SUM(ps.rent) " +
            "FROM ProductStock ps WHERE ps.username = :username AND ps.status='sold' GROUP BY ps.transport")
    List<Object[]> findTotalRentGroupedByTransportAndUsername(String username);

    @Query("SELECT SUM(ps.dpRate * ps.productQty) FROM ProductStock ps " +
            "JOIN RetailerInfo ri ON ps.customer = ri.retailerName " +
            "WHERE ps.status = 'sold' AND ri.salesPerson = :employeeName " +
            "AND EXTRACT(YEAR FROM ps.date) = :year " +
            "AND EXTRACT(MONTH FROM ps.date) = :month")
    Double getSoldValueForEmployee(@Param("employeeName") String employeeName, @Param("year") int year,
            @Param("month") int month);

    @Query("SELECT SUM(ps.productQty) FROM ProductStock ps WHERE ps.customer IN :retailerNames AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month AND ps.status = 'sold'")
    Double getTotalProductQtyForRetailers(@Param("retailerNames") List<String> retailerNames,
            @Param("year") int year,
            @Param("month") int month);

    @Query("SELECT SUM(ps.dpRate * ps.productQty) FROM ProductStock ps WHERE ps.customer IN :retailerNames AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month AND ps.status = 'sold'")
    Double getSoldValueForRetailers(@Param("retailerNames") List<String> retailerNames, @Param("year") int year,
            @Param("month") int month);

    @Query("SELECT SUM(ps.productQty) FROM ProductStock ps WHERE ps.status = 'sold' AND ps.date = CURRENT_DATE")
    Double findTotalSoldProductQtyToday();

    // @Query("SELECT ps.remainingQty FROM ProductStock ps " +
    // "WHERE ps.username = :username AND ps.productName = :productName " +
    // "ORDER BY ps.productId DESC LIMIT 1")
    // Double findLastRemainingQtyByUsernameAndProductName(@Param("username") String
    // username, @Param("productName") String productName);
    @Query("""
                SELECT ps.remainingQty
                FROM ProductStock ps
                WHERE ps.productId = (
                    SELECT MAX(p2.productId)
                    FROM ProductStock p2
                    WHERE p2.username = :username
                      AND p2.productName = :productName
                      AND p2.category = :category
                      AND p2.date = (
                          SELECT MAX(p3.date)
                          FROM ProductStock p3
                          WHERE p3.username = :username
                            AND p3.productName = :productName
                            AND p3.category = :category
                      )
                )
            """)
    Double findLastRemainingQtyByUsernameAndCategoryAndProductName(
            @Param("category") String category,
            @Param("username") String username,
            @Param("productName") String productName);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps WHERE ps.status='sold' AND ps.customer = :retailerName AND (YEAR(ps.date) < :year OR (YEAR(ps.date) = :year AND MONTH(ps.date) < :month))")
    List<RetailerDetailsDTO> findProductDetailsByUsernameAndRetailerNameBeforemonth(String retailerName, int year,
            int month);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps WHERE ps.status='sold' AND ps.customer = :retailerName AND ps.date < :startDate")
    List<RetailerDetailsDTO> findProductDetailsByUsernameAndRetailerNameBeforeDate(String retailerName,
            LocalDate startDate);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps WHERE ps.status='sold' AND ps.customer = :retailerName AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month")
    List<RetailerDetailsDTO> findProductDetailsByUsernameAndRetailerNameCurrentmonth(String retailerName, int year,
            int month);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps WHERE ps.status='sold' AND ps.customer = :retailerName AND ps.date BETWEEN :startDate AND :endDate")
    List<RetailerDetailsDTO> findProductDetailsByUsernameAndRetailerNameDatetodate(String retailerName,
            LocalDate startDate, LocalDate endDate);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :salesPerson AND ps.customer = :retailerName AND ps.status='sold' AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month")
    List<RetailerDetailsDTO> findProductDetailsBySalesPersonAndRetailerName(String salesPerson, String retailerName,
            int year, int month);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty*ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :salesPerson AND ps.customer = :retailerName AND ps.status='sold' AND ps.date between :startDate AND :endDate")
    List<RetailerDetailsDTO> findDatewiseProductDetailsBySalesPersonAndRetailerName(String salesPerson,
            String retailerName, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT COALESCE(SUM(ps.productQty * ps.purchasePrice), 0)
            FROM ProductStock ps
            WHERE ps.username = :username
            AND ps.supplier = :supplierName
            AND ps.status = 'stored'
            AND ps.date < :startOfMonth
            """)
    Double getTotalProductValueBeforeMonth(
            String username,
            String supplierName,
            LocalDate startOfMonth);

    @Query("SELECT new com.example.bake_boss_backend.dto.SupplierDetailsDTO(ps.date, ps.productName, ps.productQty, COALESCE(ps.purchasePrice, 0), ps.productQty*ps.purchasePrice, 0.0, 0.0, 'No') FROM ProductStock ps WHERE ps.username = :username AND ps.status='stored' AND ps.supplier = :supplierName  AND FUNCTION('YEAR', ps.date) = FUNCTION('YEAR', CURRENT_DATE) AND FUNCTION('MONTH', ps.date) = FUNCTION('MONTH', CURRENT_DATE)")
    List<SupplierDetailsDTO> findProductDetailsByUsernameAndSupplierName(String username, String supplierName);

    @Query("SELECT new com.example.bake_boss_backend.dto.SupplierDetailsDTO(ps.date, ps.productName, ps.productQty, COALESCE(ps.purchasePrice, 0), ps.productQty*ps.purchasePrice, 0.0, 0.0, 'No') FROM ProductStock ps WHERE ps.username = :username AND ps.status='stored' AND ps.supplier = :supplierName  AND ps.date BETWEEN :startDate AND :endDate")
    List<SupplierDetailsDTO> findDatewiseProductDetailsByUsernameAndSupplierName(String username,
            String supplierName, LocalDate startDate, LocalDate endDate);

    @Query("SELECT new com.example.bake_boss_backend.dto.TransportDetailsDTO(ps.date, ps.truckNo, SUM(ps.productQty), SUM(ps.rent), 0.0) FROM ProductStock ps WHERE ps.username = :username AND ps.status='sold' AND ps.transport = :transport AND YEAR(ps.date) = :year AND MONTH(ps.date) = :month  GROUP BY ps.date, ps.truckNo")
    List<TransportDetailsDTO> findRentDetailsByUsernameAndSupplierName(String username, String transport, int year,
            int month);

    @Query("SELECT new com.example.bake_boss_backend.dto.TransportDetailsDTO(ps.date, ps.truckNo, SUM(ps.productQty), SUM(ps.rent), 0.0) FROM ProductStock ps WHERE ps.username = :username AND ps.status='sold' AND ps.transport = :transport AND ps.date BETWEEN :startDate AND :endDate  GROUP BY ps.date, ps.truckNo")
    List<TransportDetailsDTO> findDatewiseRentDetailsByUsernameAndSupplierName(String username, String transport,
            LocalDate startDate, LocalDate endDate);

    @Modifying
    @Query("UPDATE ProductStock s SET s.remainingQty = s.remainingQty - :qtyDifference " +
            "WHERE s.productName = :productName  AND s.productId >= :productId")
    void reduceRemainingQty(@Param("productName") String productName, @Param("productId") Long productId,
            @Param("qtyDifference") Double qtyDifference);

    @Modifying
    @Query("UPDATE ProductStock s SET s.remainingQty = s.remainingQty + :qtyDifference " +
            "WHERE s.productName = :productName AND s.productId >= :productId")
    void increaseRemainingQty(@Param("productName") String productName, @Param("productId") Long productId,
            @Param("qtyDifference") Double qtyDifference);

    @Query("SELECT p.remainingQty FROM ProductStock p WHERE p.productName = :productName AND p.productId < :productId ORDER BY p.productId DESC LIMIT 1")
    Double findRemainingQtyByProductName(@Param("productName") String productName,
            @Param("productId") Long productId);

    @Modifying
    @Query("UPDATE ProductStock p SET p.remainingQty = :newRemainingQty WHERE p.productName = :productName AND p.productId = :productId")
    void updateRemainingQtyByProductName(@Param("productName") String productName,
            @Param("productId") Long productId,
            @Param("newRemainingQty") Double newRemainingQty);

    @Query("""
                SELECT COALESCE(SUM(
                    (ps.dpRate * ps.productQty) - (ps.costPrice * ps.productQty)
                ), 0)
                FROM ProductStock ps
                WHERE ps.username = :username
                  AND ps.status = 'sold'
                   AND YEAR(ps.date) = YEAR(CURRENT_DATE)
                   AND MONTH(ps.date) = MONTH(CURRENT_DATE)
            """)
    Double getMonthlySalesProfit(String username);

    @Query("""
                SELECT COALESCE(SUM(
                    (ps.dpRate * ps.productQty) - (ps.costPrice * ps.productQty)
                ), 0)
                FROM ProductStock ps
                WHERE ps.username = :username
                  AND ps.status = 'sold'
                  AND ps.date BETWEEN :from AND :to
            """)
    Double getSalesProfit(String username, LocalDate from, LocalDate to);

    @Query("""
                SELECT COALESCE(SUM(ps.rent), 0)
                FROM ProductStock ps
                WHERE ps.username = :username
                  AND ps.status = 'sold'
                  AND YEAR(ps.date) = YEAR(CURRENT_DATE)
                AND MONTH(ps.date) = MONTH(CURRENT_DATE)
            """)
    Double getMonthlyTotalRent(String username);

    @Query("""
                SELECT COALESCE(SUM(ps.rent), 0)
                FROM ProductStock ps
                WHERE ps.username = :username
                  AND ps.status = 'sold'
                  AND ps.date BETWEEN :from AND :to
            """)
    Double getTotalRent(String username, LocalDate from, LocalDate to);

    @Query("""
            SELECT new com.example.bake_boss_backend.dto.MonthlySaleDTO(
                MONTH(ps.date),
                SUM(ps.dpRate * ps.productQty)
            )
            FROM ProductStock ps
            WHERE ps.status = 'sold'
              AND ps.username = :username
              AND ps.date BETWEEN :startDate AND :endDate
            GROUP BY MONTH(ps.date)
            ORDER BY MONTH(ps.date)
            """)
    List<MonthlySaleDTO> findMonthlySaleSummary(
            @Param("username") String username,
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    @Query("""
                SELECT new com.example.bake_boss_backend.dto.MonthlySrSaleDTO(
                    ri.salesPerson,
                    MONTH(ps.date),
                    SUM(ps.productQty),
                    SUM(ps.dpRate * ps.productQty)
                )
                FROM ProductStock ps
                JOIN RetailerInfo ri
                     ON ps.customer = ri.retailerName
                WHERE ps.status = 'sold'
                  AND ps.username = :username
                  AND ps.date BETWEEN :startDate AND :endDate
                GROUP BY ri.salesPerson, MONTH(ps.date)
                ORDER BY MONTH(ps.date)
            """)
    List<MonthlySrSaleDTO> findMonthlySrSaleSummary(
            @Param("username") String username,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT COALESCE(SUM(p.costPrice*p.productQty), 0) FROM ProductStock p WHERE p.supplier = 'opening'")
    Double findTotalOpeningStock();

    @Query("""
              SELECT COALESCE(SUM(p.productQty * p.dpRate), 0)
              FROM ProductStock p
              WHERE p.status = 'sold'
            """)
    Double getTotalSoldValueByRetailer();

    @Query("""
              SELECT COALESCE(SUM(p.productQty * p.purchasePrice), 0)
              FROM ProductStock p
              WHERE p.status = 'stored' AND p.supplier!='opening'
            """)
    Double getTotalStockValue();

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty * ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :salesPerson AND ps.customer = :retailerName AND ps.status = 'sold' AND (YEAR(ps.date) <= :year OR (YEAR(ps.date) = :year AND MONTH(ps.date) < :month))")
    List<RetailerDetailsDTO> findProductDetailsBySalesPersonAndRetailerNameBeforemonth(String salesPerson,
            String retailerName, int year, int month);

    @Query("SELECT new com.example.bake_boss_backend.dto.RetailerDetailsDTO(ps.date, ps.note, ps.productName, ps.productQty, ps.dpRate, ps.productQty * ps.dpRate, 0.0, 0.0, 0.0) FROM ProductStock ps JOIN RetailerInfo ri ON ps.customer = ri.retailerName WHERE ri.salesPerson = :salesPerson AND ps.customer = :retailerName AND ps.status = 'sold' AND ps.date < :startDate")
    List<RetailerDetailsDTO> findProductDetailsBySalesPersonAndRetailerNameBeforeDate(
            @Param("salesPerson") String salesPerson,
            @Param("retailerName") String retailerName,
            @Param("startDate") LocalDate startDate);

    @Modifying
    @Transactional
    @Query("UPDATE ProductStock p SET p.customer = :newName WHERE p.customer = :oldName")
    void updateCustomerName(@Param("oldName") String oldName, @Param("newName") String newName);

    // @Query("""
    // SELECT p
    // FROM ProductStock p
    // WHERE p.username = :username
    // AND p.date >= :startDate
    // AND p.date <= :endDate
    // ORDER BY p.date ASC
    // """)
    // List<ProductStock> getCurrentMonthData(
    // @Param("username") String username,
    // @Param("startDate") LocalDate startDate,
    // @Param("endDate") LocalDate endDate);

    @Query("""
                SELECT p
                FROM ProductStock p
                WHERE p.username = :username
                  AND p.date BETWEEN :startDate AND :endDate
                ORDER BY
                    p.category,
                    p.productName,
                    p.date,
                    p.productId
            """)
    List<ProductStock> getCurrentMonthData(
            @Param("username") String username,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
                SELECT new com.example.bake_boss_backend.dto.SingleRetailerBalanceDTO(
                    COALESCE(
                        SUM(ps.dpRate * ps.productQty)
                        -
                        COALESCE((
                            SELECT SUM(rp.amount)
                            FROM RetailerPayment rp
                            WHERE rp.retailerName = :retailer
                            AND rp.username = :username
                        ),0)
                        -
                        COALESCE((
                            SELECT SUM(rc.amount)
                            FROM RetailerCommission rc
                            WHERE rc.retailerName = :retailer
                            AND rc.username = :username
                        ),0),
                        0
                    ),

                    COALESCE((
                        SELECT ps2.dpRate
                        FROM ProductStock ps2
                        WHERE ps2.customer = :retailer
                        AND ps2.username = :username
                        AND ps2.status = 'sold'
                        ORDER BY ps2.date DESC, ps2.productId DESC
                        LIMIT 1
                    ),0)
                )
                FROM ProductStock ps
                WHERE ps.customer = :retailer
                AND ps.username = :username
                AND ps.status = 'sold'
            """)
    SingleRetailerBalanceDTO getRetailerBalance(@Param("retailer") String retailer,
            @Param("username") String username);

    @Query("""
                SELECT
                    p.warehouse,
                    p.category,
                    p.productName,
                    COALESCE(
                        SUM(
                            CASE
                                WHEN p.status = 'stored' THEN p.productQty
                                WHEN p.status = 'sold' THEN -p.productQty
                                WHEN p.status = 'transfer-in' THEN p.productQty
                                WHEN p.status = 'transfer-out' THEN -p.productQty
                                ELSE 0
                            END
                        ),
                        0
                    )
                FROM ProductStock p
                WHERE p.username = :username
                  AND p.date < :startDate
                GROUP BY
                    p.warehouse,
                    p.category,
                    p.productName
            """)
    List<Object[]> getOpeningStock(
            @Param("username") String username,
            @Param("startDate") LocalDate startDate);

    // Opening stock:
    // All previous stored stock minus all previous sold stock.
    @Query("""
                SELECT
                    COALESCE(SUM(
                        CASE
                            WHEN LOWER(p.status) = 'stored'
                            THEN p.costPrice * p.productQty
                            WHEN LOWER(p.status) = 'sold'
                            THEN -(p.costPrice * p.productQty)
                            ELSE 0
                        END
                    ), 0)
                FROM ProductStock p
                WHERE p.username = :username
                AND p.date < :from
            """)
    Double getOpeningStockValue(
            @Param("username") String username,
            @Param("from") LocalDate from);

    // Purchases during the selected period.
    @Query("""
                SELECT COALESCE(SUM(p.costPrice * p.productQty), 0)
                FROM ProductStock p
                WHERE p.username = :username
                AND LOWER(p.status) = 'stored'
                AND p.date BETWEEN :from AND :to
            """)
    Double getPurchaseStockValue(
            @Param("username") String username,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    // Cost value of stock sold during the selected period.
    @Query("""
                SELECT COALESCE(SUM(p.costPrice * p.productQty), 0)
                FROM ProductStock p
                WHERE p.username = :username
                AND LOWER(p.status) = 'sold'
                AND p.date BETWEEN :from AND :to
            """)
    Double getSoldStockCostValue(
            @Param("username") String username,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("""
                SELECT COALESCE(SUM(ps.productQty), 0)
                FROM ProductStock ps
                WHERE ps.status = 'stored'
                AND ps.category = :category
                AND ps.productName = :productName
                AND ps.username = :username
            """)
    Double getTotalPurchasedQty(
            @Param("category") String category,
            @Param("productName") String productName,
            @Param("username") String username);

    @Query("""
                SELECT COALESCE(SUM(ss.productQty), 0)
                FROM ProductStock ss
                WHERE ss.status = 'sold'
                AND ss.category = :category
                AND ss.productName = :productName
                AND ss.username = :username
            """)
    Double getTotalSoldQty(
            @Param("category") String category,
            @Param("productName") String productName,
            @Param("username") String username);
}
