package com.expensetracker.expensetracker.controllers;

import com.expensetracker.expensetracker.models.User;
import com.expensetracker.expensetracker.services.NoteService;
import com.expensetracker.expensetracker.services.TransactionService;
import com.expensetracker.expensetracker.services.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Controller
public class DashboardController {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private UserRepository userRepository;

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found: " + email));
    }

    @GetMapping("/dashboard")
    public String showDashboard(Model model, HttpServletRequest request) {
        User user = currentUser();

        model.addAttribute("pageTitle", "Dashboard - Expense Tracker");
        model.addAttribute("requestURI", request.getRequestURI());
        model.addAttribute("userName",
                (user.getName() != null && !user.getName().isBlank())
                        ? user.getName()
                        : user.getFullName());
        model.addAttribute("notes", noteService.getAllNotes());
        return "index";
    }

    @GetMapping("/total-expenses")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> getTotalExpenses() {
        return ResponseEntity.ok(transactionService.getTotalExpenses(currentUser()));
    }

    @GetMapping("/total-incomes")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> getTotalIncomes() {
        return ResponseEntity.ok(transactionService.getTotalIncomes(currentUser()));
    }

    @GetMapping("/total-transactions")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> getTotalTransactions() {
        return ResponseEntity.ok(transactionService.getTotalTransactions(currentUser()));
    }

    @GetMapping("/total-incomes-by-month")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> getTotalIncomesByMonth() {
        return ResponseEntity.ok(transactionService.getTotalIncomesByMonth(currentUser()));
    }

    @GetMapping("/total-expenses-by-month")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> getTotalExpensesByMonth() {
        return ResponseEntity.ok(transactionService.getTotalExpensesByMonth(currentUser()));
    }

    @GetMapping("/total-transactions-by-month")
    @ResponseBody
    public ResponseEntity<Map<String, Integer>> getTotalTransactionsByMonth() {
        return ResponseEntity.ok(transactionService.getTotalTransactionsByMonth(currentUser()));
    }

    @GetMapping("/current-balance")
    @ResponseBody
    public ResponseEntity<Double> getCurrentBalance() {
        return ResponseEntity.ok(transactionService.getCurrentBalance(currentUser()));
    }

    @GetMapping("/whoami")
    @ResponseBody
    public String whoAmI() {
        User u = currentUser();
        return "Logged in as: " + u.getEmail() + " | user_id=" + u.getId();
    }

    @GetMapping("/balance-summary")
    @ResponseBody
    public ResponseEntity<Map<String, Double>> balanceSummary() {
        return ResponseEntity.ok(transactionService.getBalanceSummary(currentUser()));
    }

    @GetMapping("/expenses-by-category")
    @ResponseBody
    public Map<String, Double> expensesByCategory(Authentication auth,
                                                  @RequestParam(required = false) String start,
                                                  @RequestParam(required = false) String end) {

        User user = userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocalDate startDate = (start == null) ? LocalDate.now().withDayOfMonth(1) : LocalDate.parse(start);
        LocalDate endDate = (end == null) ? LocalDate.now() : LocalDate.parse(end);

        return transactionService.getExpensesByCategory(user, startDate, endDate);
    }

    @GetMapping("/expenses-by-category-details")
    @ResponseBody
    public Map<String, List<Map<String, Object>>> expensesByCategoryDetails(Authentication authentication) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        return transactionService.getExpenseDetailsByCategory(user);
    }

    @Autowired
    private NoteService noteService;

    @PostMapping("/save-note")
    public String saveNote(@RequestParam("content") String content) {
        noteService.saveNote(content);
        return "redirect:/dashboard";
    }





    @GetMapping("/delete-note/{id}")
    public String deleteNote(@PathVariable Long id) {
        noteService.deleteNote(id);
        return "redirect:/dashboard";
    }

    @PostMapping("/update-note")
    public String updateNote(@RequestParam Long id,
                             @RequestParam String content) {
        noteService.updateNote(id, content);
        return "redirect:/dashboard";
    }

    @GetMapping("/pin-note/{id}")
    public String pinNote(@PathVariable Long id) {
        noteService.togglePin(id);
        return "redirect:/dashboard";
    }
}