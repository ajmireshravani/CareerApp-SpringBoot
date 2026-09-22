package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.Transaction;
import com.expensetracker.expensetracker.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    // ✅ List only current user transactions
    Page<Transaction> findByUser(User user, Pageable pageable);

    // ✅ Secure fetch by id + user
    Optional<Transaction> findByIdAndUser(Long id, User user);

    // ✅ Secure exists by id + user (for delete checks)
    boolean existsByIdAndUser(Long id, User user);

    // ✅ FILTERED SEARCH (USER SAFE)
    @Query("""
        SELECT t FROM Transaction t
        WHERE t.user = :user
          AND (:description IS NULL OR t.description LIKE %:description%)
          AND (
                :amount IS NULL OR
                ( :amountFilter = '='  AND t.amount = :amount ) OR
                ( :amountFilter = '<=' AND t.amount <= :amount ) OR
                ( :amountFilter = '>=' AND t.amount >= :amount )
          )
          AND (:startDate IS NULL OR t.date >= :startDate)
          AND (:endDate   IS NULL OR t.date <= :endDate)
        """)
    Page<Transaction> findFilteredTransactionsByUser(
            @Param("user") User user,
            @Param("description") String description,
            @Param("amount") BigDecimal amount,
            @Param("amountFilter") String amountFilter,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable
    );

    // ===================== DASHBOARD TOTALS (USER SAFE) =====================

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user = :user
          AND t.transactionType = 'EXPENSE'
          AND t.date BETWEEN :startDate AND :endDate
        """)
    double sumExpensesBetweenDates(
            @Param("user") User user,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user = :user
          AND t.transactionType = 'INCOME'
          AND t.date BETWEEN :startDate AND :endDate
        """)
    double sumIncomesBetweenDates(
            @Param("user") User user,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT COUNT(t)
        FROM Transaction t
        WHERE t.user = :user
          AND t.date BETWEEN :startDate AND :endDate
        """)
    Long countTransactionsBetweenDates(
            @Param("user") User user,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT COUNT(t)
        FROM Transaction t
        WHERE t.user = :user
          AND t.date >= :startDate
          AND t.date <= :endDate
        """)
    int countTransactionsMonth(
            @Param("user") User user,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
    @Query("""
SELECT MONTH(t.date), COALESCE(SUM(t.amount), 0)
FROM Transaction t
WHERE t.user = :user
  AND t.transactionType = 'INCOME'
  AND YEAR(t.date) = :year
GROUP BY MONTH(t.date)
""")
    List<Object[]> sumIncomesByMonth(@Param("user") User user, @Param("year") int year);

    @Query("""
SELECT MONTH(t.date), COALESCE(SUM(t.amount), 0)
FROM Transaction t
WHERE t.user = :user
  AND t.transactionType = 'EXPENSE'
  AND YEAR(t.date) = :year
GROUP BY MONTH(t.date)
""")
    List<Object[]> sumExpensesByMonth(@Param("user") User user, @Param("year") int year);

    @Query("""
SELECT MONTH(t.date), COUNT(t)
FROM Transaction t
WHERE t.user = :user
  AND YEAR(t.date) = :year
GROUP BY MONTH(t.date)
""")
    List<Object[]> countTransactionsByMonth(@Param("user") User user, @Param("year") int year);

    @Query("""
    SELECT COALESCE(SUM(t.amount), 0)
    FROM Transaction t
    WHERE t.user = :user
      AND t.transactionType = 'INCOME'
""")
    Double totalIncome(@Param("user") User user);

    @Query("""
    SELECT COALESCE(SUM(t.amount), 0)
    FROM Transaction t
    WHERE t.user = :user
      AND t.transactionType = 'EXPENSE'
""")
    Double totalExpense(@Param("user") User user);

    long countByCategory_Id(Long categoryid);

    @Query("""
   SELECT t.category.name, SUM(t.amount)
   FROM Transaction t
   WHERE t.user = :user
     AND t.transactionType = com.expensetracker.expensetracker.models.Transaction.TransactionType.EXPENSE
     AND t.date BETWEEN :start AND :end
   GROUP BY t.category.name
   ORDER BY SUM(t.amount) DESC
""")
    List<Object[]> sumExpensesByCategory(@Param("user") User user,
                                         @Param("start") LocalDate start,
                                         @Param("end") LocalDate end);

    @Query("""
    SELECT t.category.name, COALESCE(SUM(t.amount),0)
    FROM Transaction t
    WHERE t.user = :user
      AND t.transactionType = com.expensetracker.expensetracker.models.Transaction.TransactionType.EXPENSE
    GROUP BY t.category.name
    ORDER BY SUM(t.amount) DESC
""")
    List<Object[]> sumExpensesByCategory(@Param("user") User user);

    @Query("""
    SELECT t.category.name, t.description, t.amount, t.date
    FROM Transaction t
    WHERE t.user = :user
      AND t.transactionType = com.expensetracker.expensetracker.models.Transaction.TransactionType.EXPENSE
    ORDER BY t.date DESC, t.amount DESC
""")
    List<Object[]> expenseDetailsByCategory(@Param("user") User user);

    // All transactions for full report (both income and expense)
    @Query("""
    SELECT t FROM Transaction t
    WHERE t.user = :user
    ORDER BY t.date DESC
""")
    List<Transaction> findAllByUserOrderByDateDesc(@Param("user") User user);

    // All transactions filtered by category name
    @Query("""
    SELECT t FROM Transaction t
    WHERE t.user = :user
      AND t.category.name = :categoryName
    ORDER BY t.date DESC
""")
    List<Transaction> findByUserAndCategoryName(@Param("user") User user,
                                                @Param("categoryName") String categoryName);



}