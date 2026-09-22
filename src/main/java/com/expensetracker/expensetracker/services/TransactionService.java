package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.Transaction;
import com.expensetracker.expensetracker.models.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.Month;

@Service
public class TransactionService {

    @Autowired
    private TransactionRepository transactionRepository;

    // ✅ USER SAFE FILTER SEARCH
    public Page<Transaction> findTransactions(
            User user,
            String description,
            BigDecimal amount,
            String amountFilter,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    ) {
        // If amountFilter missing but amount exists, default to "="
        if (amount != null && (amountFilter == null || amountFilter.isBlank())) {
            amountFilter = "=";
        }

        return transactionRepository.findFilteredTransactionsByUser(
                user, description, amount, amountFilter, startDate, endDate, pageable
        );
    }

    // ✅ USER SAFE GET BY ID
    public Transaction getTransactionById(User user, Long id) {
        return transactionRepository.findByIdAndUser(id, user).orElse(null);
    }

    // ===================== DASHBOARD TOTALS (USER SAFE) =====================

    public Map<String, Double> getTotalExpenses(User user) {
        Map<String, Double> totals = new LinkedHashMap<>();

        LocalDate now = LocalDate.now();

        // Monthly
        YearMonth ym = YearMonth.from(now);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();

        // Weekly
        LocalDate weekStart = now.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = now.with(DayOfWeek.SUNDAY);

        // Yearly
        LocalDate yearStart = Year.now().atDay(1);
        LocalDate yearEnd = Year.now().atMonth(12).atEndOfMonth();

        totals.put("monthly", transactionRepository.sumExpensesBetweenDates(user, monthStart, monthEnd));
        totals.put("weekly", transactionRepository.sumExpensesBetweenDates(user, weekStart, weekEnd));
        totals.put("yearly", transactionRepository.sumExpensesBetweenDates(user, yearStart, yearEnd));

        return totals;
    }

    public Map<String, Double> getTotalIncomes(User user) {
        Map<String, Double> totals = new LinkedHashMap<>();

        LocalDate now = LocalDate.now();

        YearMonth ym = YearMonth.from(now);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();

        LocalDate weekStart = now.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = now.with(DayOfWeek.SUNDAY);

        LocalDate yearStart = Year.now().atDay(1);
        LocalDate yearEnd = Year.now().atMonth(12).atEndOfMonth();

        totals.put("monthly", transactionRepository.sumIncomesBetweenDates(user, monthStart, monthEnd));
        totals.put("weekly", transactionRepository.sumIncomesBetweenDates(user, weekStart, weekEnd));
        totals.put("yearly", transactionRepository.sumIncomesBetweenDates(user, yearStart, yearEnd));

        return totals;
    }

    public Map<String, Double> getTotalTransactions(User user) {
        Map<String, Double> totals = new LinkedHashMap<>();

        LocalDate now = LocalDate.now();

        YearMonth ym = YearMonth.from(now);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();

        LocalDate weekStart = now.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = now.with(DayOfWeek.SUNDAY);

        LocalDate yearStart = Year.now().atDay(1);
        LocalDate yearEnd = Year.now().atMonth(12).atEndOfMonth();

        totals.put("monthly", (double) transactionRepository.countTransactionsBetweenDates(user, monthStart, monthEnd));
        totals.put("weekly", (double) transactionRepository.countTransactionsBetweenDates(user, weekStart, weekEnd));
        totals.put("yearly", (double) transactionRepository.countTransactionsBetweenDates(user, yearStart, yearEnd));

        return totals;
    }


    public Map<String, Double> getTotalIncomesByMonth(User user) {
        int year = LocalDate.now().getYear();

        Map<String, Double> result = new LinkedHashMap<>();
        // Fill all months with 0 first (so chart always has 12 points)
        for (Month m : Month.values()) {
            result.put(m.name(), 0.0); // keys: JANUARY, FEBRUARY...
        }

        List<Object[]> rows = transactionRepository.sumIncomesByMonth(user, year);
        for (Object[] r : rows) {
            int monthNumber = (Integer) r[0];      // 1-12
            double total = ((Number) r[1]).doubleValue();
            String key = Month.of(monthNumber).name(); // "JANUARY"
            result.put(key, total);
        }

        return result;
    }

    public Map<String, Double> getTotalExpensesByMonth(User user) {
        int year = LocalDate.now().getYear();

        Map<String, Double> result = new LinkedHashMap<>();
        for (Month m : Month.values()) {
            result.put(m.name(), 0.0);
        }

        List<Object[]> rows = transactionRepository.sumExpensesByMonth(user, year);
        for (Object[] r : rows) {
            int monthNumber = (Integer) r[0];
            double total = ((Number) r[1]).doubleValue();
            String key = Month.of(monthNumber).name();
            result.put(key, total);
        }

        return result;
    }

    public Map<String, Integer> getTotalTransactionsByMonth(User user) {
        int year = LocalDate.now().getYear();

        Map<String, Integer> result = new LinkedHashMap<>();
        for (Month m : Month.values()) {
            result.put(m.name(), 0);
        }

        List<Object[]> rows = transactionRepository.countTransactionsByMonth(user, year);
        for (Object[] r : rows) {
            int monthNumber = (Integer) r[0];
            int count = ((Number) r[1]).intValue();
            String key = Month.of(monthNumber).name();
            result.put(key, count);
        }

        return result;


    }

    public double getCurrentBalance(User user) {
        double income = transactionRepository.totalIncome(user);
        double expense = transactionRepository.totalExpense(user);
        return income - expense;
    }
    public Map<String, Double> getBalanceSummary(User user) {
        double income = transactionRepository.totalIncome(user);
        double expense = transactionRepository.totalExpense(user);
        double balance = income - expense;

        Map<String, Double> map = new LinkedHashMap<>();
        map.put("income", income);
        map.put("expense", expense);
        map.put("balance", balance);
        return map;
    }
    public Map<String, Double> getExpensesByCategory(User user, LocalDate start, LocalDate end) {
        Map<String, Double> result = new LinkedHashMap<>();
        List<Object[]> rows = transactionRepository.sumExpensesByCategory(user, start, end);

        for (Object[] r : rows) {
            String name = (String) r[0];
            double total = ((Number) r[1]).doubleValue();
            result.put(name, total);
        }
        return result;
    }
    public Map<String, Double> getExpensesByCategory(User user) {
        Map<String, Double> map = new LinkedHashMap<>();

        List<Object[]> rows = transactionRepository.sumExpensesByCategory(user);
        for (Object[] r : rows) {
            String categoryName = (String) r[0];
            double total = ((Number) r[1]).doubleValue();
            map.put(categoryName, total);
        }
        return map;
    }
    public Map<String, List<Map<String, Object>>> getExpenseDetailsByCategory(User user) {
        Map<String, List<Map<String, Object>>> map = new LinkedHashMap<>();

        List<Object[]> rows = transactionRepository.expenseDetailsByCategory(user);

        for (Object[] r : rows) {
            String category = (String) r[0];
            String description = (String) r[1];
            double amount = ((Number) r[2]).doubleValue();
            String date = r[3] != null ? r[3].toString() : null;

            map.putIfAbsent(category, new java.util.ArrayList<>());

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("description", description);
            item.put("amount", amount);
            item.put("date", date);

            map.get(category).add(item);
        }

        return map;
    }



}