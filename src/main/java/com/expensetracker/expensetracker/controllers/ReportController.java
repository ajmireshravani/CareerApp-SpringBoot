package com.expensetracker.expensetracker.controllers;

import com.expensetracker.expensetracker.models.User;
import com.expensetracker.expensetracker.services.CategoryService;
import com.expensetracker.expensetracker.services.EmailService;
import com.expensetracker.expensetracker.services.PdfReportService;
import com.expensetracker.expensetracker.services.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/reports")
public class ReportController {

    @Autowired private PdfReportService pdfReportService;
    @Autowired private EmailService emailService;
    @Autowired private UserRepository userRepository;
    @Autowired private CategoryService categoryService;

    private User currentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    // ── Reports page ──────────────────────────────────────────────────────────
    @GetMapping
    public String reportsPage(Model model) {
        model.addAttribute("categories", categoryService.getAllCategories());
        model.addAttribute("pageTitle", "Reports - Expense Tracker");
        model.addAttribute("requestURI", "/reports");
        return "reports";
    }

    // ── Download full report PDF ──────────────────────────────────────────────
    @GetMapping("/download/full")
    public void downloadFullReport(HttpServletResponse response) throws Exception {
        User user = currentUser();
        byte[] pdf = pdfReportService.generateFullReport(user);

        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"expense-report-full.pdf\"");
        response.setContentLength(pdf.length);
        response.getOutputStream().write(pdf);
    }

    // ── Download category report PDF ──────────────────────────────────────────
    @GetMapping("/download/category")
    public void downloadCategoryReport(@RequestParam String category,
                                       HttpServletResponse response) throws Exception {
        User user = currentUser();
        byte[] pdf = pdfReportService.generateCategoryReport(user, category);

        String safeName = category.replaceAll("[^a-zA-Z0-9]", "-").toLowerCase();
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"report-" + safeName + ".pdf\"");
        response.setContentLength(pdf.length);
        response.getOutputStream().write(pdf);
    }

    // ── Email full report ──────────────────────────────────────────────────────
    @PostMapping("/email/full")
    public String emailFullReport(RedirectAttributes ra) {
        User user = currentUser();
        try {
            byte[] pdf = pdfReportService.generateFullReport(user);
            emailService.sendReportEmail(user.getEmail(), user.getFullName(),
                    pdf, "Full Transaction Report", "expense-report-full.pdf");
            ra.addFlashAttribute("success", "Full report sent to " + user.getEmail());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Failed to send report: " + e.getMessage());
        }
        return "redirect:/reports";
    }

    // ── Email category report ─────────────────────────────────────────────────
    @PostMapping("/email/category")
    public String emailCategoryReport(@RequestParam String category,
                                      RedirectAttributes ra) {
        User user = currentUser();
        try {
            byte[] pdf = pdfReportService.generateCategoryReport(user, category);
            String safeName = category.replaceAll("[^a-zA-Z0-9]", "-").toLowerCase();
            emailService.sendReportEmail(user.getEmail(), user.getFullName(),
                    pdf, category + " Report", "report-" + safeName + ".pdf");
            ra.addFlashAttribute("success", category + " report sent to " + user.getEmail());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Failed to send report: " + e.getMessage());
        }
        return "redirect:/reports";
    }
}
