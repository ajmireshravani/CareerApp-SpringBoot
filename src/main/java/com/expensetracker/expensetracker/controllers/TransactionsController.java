package com.expensetracker.expensetracker.controllers;

import com.expensetracker.expensetracker.models.Category;
import com.expensetracker.expensetracker.models.Transaction;
import com.expensetracker.expensetracker.models.User;
import com.expensetracker.expensetracker.services.CategoryService;
import com.expensetracker.expensetracker.services.TransactionService;
import com.expensetracker.expensetracker.services.TransactionRepository;
import com.expensetracker.expensetracker.services.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/transactions")
public class TransactionsController {

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private UserRepository userRepository;

    // ✅ Helper: get logged-in user
    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found: " + email));
    }

    // ===================== LIST TRANSACTIONS (WITH FILTER + PAGINATION) =====================
    @GetMapping
    public String listTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) BigDecimal amount,
            @RequestParam(required = false) String amountFilter,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            Model model,
            HttpServletRequest request
    ) {
        Pageable pageable = PageRequest.of(page, size);

        Page<Transaction> transactions = transactionService.findTransactions(
                currentUser(), description, amount, amountFilter, startDate, endDate, pageable
        );

        model.addAttribute("requestURI", request.getRequestURI());
        model.addAttribute("transactions", transactions);

        model.addAttribute("description", description);
        model.addAttribute("amount", amount);
        model.addAttribute("amountFilter", amountFilter);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);

        return "transactions";
    }

    // ===================== SHOW ADD TRANSACTION FORM =====================
    @GetMapping("/add")
    public String showTransactionForm(Model model, HttpServletRequest request) {
        List<Category> categories = categoryService.getAllCategories();

        model.addAttribute("requestURI", request.getRequestURI());
        model.addAttribute("categories", categories);
        model.addAttribute("transaction", new Transaction());
        model.addAttribute("pageTitle", "Add New Transaction - Expense Tracker");

        return "add-transaction";
    }

    // ===================== SAVE NEW TRANSACTION =====================
    @PostMapping("/add")
    public String saveTransaction(
            @Valid @ModelAttribute("transaction") Transaction transaction,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.getAllCategories());
            model.addAttribute("pageTitle", "Add New Transaction - Expense Tracker");
            return "add-transaction";
        }

        // ✅ VERY IMPORTANT: attach current user before save
        transaction.setUser(currentUser());

        transactionRepository.save(transaction);
        redirectAttributes.addFlashAttribute("successMessage", "Transaction added successfully!");
        return "redirect:/transactions";
    }

    // ===================== VIEW TRANSACTION AS JSON (USER SAFE) =====================
    @GetMapping("/view/{id}")
    @ResponseBody
    public ResponseEntity<Transaction> viewTransaction(@PathVariable Long id) {

        Transaction transaction = transactionRepository
                .findByIdAndUser(id, currentUser())
                .orElse(null);

        if (transaction != null) {
            return ResponseEntity.ok(transaction);
        }
        return ResponseEntity.notFound().build();
    }

    // ===================== SHOW EDIT FORM (USER SAFE) =====================
    @GetMapping("/edit/{id}")
    public String showEditForm(@PathVariable Long id, Model model, HttpServletRequest request,
                               RedirectAttributes redirectAttributes) {

        Transaction transaction = transactionRepository
                .findByIdAndUser(id, currentUser())
                .orElse(null);

        if (transaction == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Transaction not found!");
            return "redirect:/transactions";
        }

        model.addAttribute("requestURI", request.getRequestURI());
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("transaction", transaction);
        model.addAttribute("pageTitle", "Edit Transaction - Expense Tracker");

        return "edit-transaction";
    }

    // ===================== UPDATE TRANSACTION (USER SAFE) =====================
    @PostMapping("/edit/{id}")
    public String updateTransaction(
            @PathVariable Long id,
            @Valid @ModelAttribute("transaction") Transaction transaction,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        User user = currentUser();

        // ✅ Ensure transaction belongs to current user
        Transaction existing = transactionRepository.findByIdAndUser(id, user).orElse(null);
        if (existing == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Transaction not found!");
            return "redirect:/transactions";
        }

        if (result.hasErrors()) {
            model.addAttribute("categories", categoryService.getAllCategories());
            model.addAttribute("pageTitle", "Edit Transaction - Expense Tracker");
            return "edit-transaction";
        }

        // ✅ Keep correct id + user
        transaction.setId(id);
        transaction.setUser(user);

        transactionRepository.save(transaction);

        redirectAttributes.addFlashAttribute("successMessage", "Transaction updated successfully!");
        return "redirect:/transactions";
    }

    // ===================== DELETE TRANSACTION (USER SAFE) =====================
    @GetMapping("/delete/{id}")
    public String deleteTransaction(@PathVariable Long id, RedirectAttributes redirectAttributes) {

        User user = currentUser();

        Transaction tx = transactionRepository.findByIdAndUser(id, user).orElse(null);
        if (tx == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Transaction not found!");
            return "redirect:/transactions";
        }

        transactionRepository.delete(tx);
        redirectAttributes.addFlashAttribute("successMessage", "Transaction deleted successfully!");
        return "redirect:/transactions";
    }
}
