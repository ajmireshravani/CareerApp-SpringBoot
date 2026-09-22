package com.expensetracker.expensetracker.services;

import com.expensetracker.expensetracker.models.Transaction;
import com.expensetracker.expensetracker.models.User;
import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PdfReportService {

    @Autowired
    private TransactionRepository transactionRepository;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    // Colours
    private static final BaseColor DARK_BG    = new BaseColor(15, 23, 42);      // #0f172a
    private static final BaseColor AMBER      = new BaseColor(245, 166, 35);    // #f5a623
    private static final BaseColor HEADER_BG  = new BaseColor(30, 41, 59);      // #1e293b
    private static final BaseColor ROW_ALT    = new BaseColor(241, 245, 249);   // #f1f5f9
    private static final BaseColor ROW_WHITE  = BaseColor.WHITE;
    private static final BaseColor GREEN      = new BaseColor(5, 150, 105);
    private static final BaseColor RED        = new BaseColor(220, 38, 38);
    private static final BaseColor MUTED      = new BaseColor(100, 116, 139);

    // ─── FULL REPORT ─────────────────────────────────────────────────────────
    public byte[] generateFullReport(User user) throws Exception {
        List<Transaction> all = transactionRepository.findAllByUserOrderByDateDesc(user);
        return buildPdf("Full Transaction Report", user, all, null);
    }

    // ─── CATEGORY-WISE REPORT ─────────────────────────────────────────────────
    public byte[] generateCategoryReport(User user, String categoryName) throws Exception {
        List<Transaction> txs = transactionRepository.findByUserAndCategoryName(user, categoryName);
        return buildPdf("Report: " + categoryName, user, txs, categoryName);
    }

    // ─── PDF BUILDER ──────────────────────────────────────────────────────────
    private byte[] buildPdf(String title, User user,
                             List<Transaction> transactions,
                             String categoryFilter) throws Exception {

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 60, 40);
        PdfWriter writer = PdfWriter.getInstance(doc, out);

        // Page border event
        writer.setPageEvent(new PageBorderEvent());

        doc.open();

        // ── Header block ──────────────────────────────────────────────────────
        PdfPTable header = new PdfPTable(1);
        header.setWidthPercentage(100);
        PdfPCell hCell = new PdfPCell();
        hCell.setBackgroundColor(DARK_BG);
        hCell.setPadding(18);
        hCell.setBorder(Rectangle.NO_BORDER);

        Font brandFont = new Font(Font.FontFamily.HELVETICA, 18, Font.BOLD, AMBER);
        Font titleFont = new Font(Font.FontFamily.HELVETICA, 13, Font.NORMAL, BaseColor.WHITE);
        Font subFont   = new Font(Font.FontFamily.HELVETICA, 9,  Font.NORMAL, new BaseColor(148, 163, 184));

        Paragraph brand = new Paragraph("₹ Expense Tracker", brandFont);
        brand.setSpacingAfter(4);
        Paragraph titleP = new Paragraph(title, titleFont);
        titleP.setSpacingAfter(3);
        Paragraph meta = new Paragraph(
            "Generated for: " + user.getFullName() + "   |   Date: " +
            LocalDate.now().format(DATE_FMT), subFont);

        hCell.addElement(brand);
        hCell.addElement(titleP);
        hCell.addElement(meta);
        header.addCell(hCell);
        doc.add(header);
        doc.add(Chunk.NEWLINE);

        // ── Summary cards ─────────────────────────────────────────────────────
        double totalIncome  = transactions.stream()
                .filter(t -> t.getTransactionType() == Transaction.TransactionType.INCOME)
                .mapToDouble(Transaction::getAmount).sum();
        double totalExpense = transactions.stream()
                .filter(t -> t.getTransactionType() == Transaction.TransactionType.EXPENSE)
                .mapToDouble(Transaction::getAmount).sum();
        double balance = totalIncome - totalExpense;

        PdfPTable summary = new PdfPTable(3);
        summary.setWidthPercentage(100);
        summary.setSpacingAfter(14);
        addSummaryCard(summary, "Total Income",  formatINR(totalIncome),  GREEN);
        addSummaryCard(summary, "Total Expense", formatINR(totalExpense), RED);
        addSummaryCard(summary, "Net Balance",
                formatINR(Math.max(balance, 0)),
                balance >= 0 ? GREEN : RED);
        doc.add(summary);

        // ── Category breakdown (only in full report) ──────────────────────────
        if (categoryFilter == null && !transactions.isEmpty()) {
            doc.add(sectionTitle("Breakdown by Category"));
            Map<String, Double> catMap = transactions.stream()
                    .filter(t -> t.getTransactionType() == Transaction.TransactionType.EXPENSE)
                    .collect(Collectors.groupingBy(
                            t -> t.getCategory().getName(),
                            Collectors.summingDouble(Transaction::getAmount)
                    ));

            if (!catMap.isEmpty()) {
                PdfPTable catTable = new PdfPTable(new float[]{3f, 2f, 2f});
                catTable.setWidthPercentage(100);
                catTable.setSpacingAfter(14);
                addTableHeader(catTable, "Category", "Total Spent", "% of Expenses");
                double grandTotal = catMap.values().stream().mapToDouble(Double::doubleValue).sum();
                boolean alt = false;
                for (Map.Entry<String, Double> e : catMap.entrySet().stream()
                        .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                        .collect(Collectors.toList())) {
                    double pct = grandTotal > 0 ? (e.getValue() / grandTotal) * 100 : 0;
                    addDataRow(catTable, alt,
                            e.getKey(),
                            formatINR(e.getValue()),
                            String.format("%.1f%%", pct));
                    alt = !alt;
                }
                doc.add(catTable);
            }
        }

        // ── Transaction table ─────────────────────────────────────────────────
        doc.add(sectionTitle(categoryFilter != null
                ? "Transactions in: " + categoryFilter
                : "All Transactions"));

        if (transactions.isEmpty()) {
            Font noData = new Font(Font.FontFamily.HELVETICA, 10, Font.ITALIC, MUTED);
            doc.add(new Paragraph("No transactions found.", noData));
        } else {
            PdfPTable txTable = new PdfPTable(new float[]{1.8f, 2.8f, 1.8f, 1.5f, 1.5f});
            txTable.setWidthPercentage(100);
            txTable.setSpacingAfter(14);
            addTableHeader(txTable, "Date", "Description", "Category", "Type", "Amount");

            boolean alt = false;
            for (Transaction t : transactions) {
                boolean isExpense = t.getTransactionType() == Transaction.TransactionType.EXPENSE;
                addDataRow(txTable, alt,
                        t.getDate().format(DATE_FMT),
                        t.getDescription(),
                        t.getCategory().getName(),
                        isExpense ? "Expense" : "Income",
                        (isExpense ? "- " : "+ ") + formatINR(t.getAmount()));
                alt = !alt;
            }
            doc.add(txTable);
        }

        // ── Footer ────────────────────────────────────────────────────────────
        Font footerFont = new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, MUTED);
        Paragraph footer = new Paragraph(
            "This report was automatically generated by Expense Tracker on " +
            LocalDate.now().format(DATE_FMT) + ". Confidential.", footerFont);
        footer.setAlignment(Element.ALIGN_CENTER);
        footer.setSpacingBefore(10);
        doc.add(footer);

        doc.close();
        return out.toByteArray();
    }

    // ── Summary card cell ──────────────────────────────────────────────────────
    private void addSummaryCard(PdfPTable table, String label, String value, BaseColor valueColor) {
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(HEADER_BG);
        cell.setPadding(12);
        cell.setBorderColor(new BaseColor(51, 65, 85));
        cell.setBorderWidth(1);

        Font lFont = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL, new BaseColor(148, 163, 184));
        Font vFont = new Font(Font.FontFamily.HELVETICA, 13, Font.BOLD, valueColor);

        Paragraph lp = new Paragraph(label.toUpperCase(), lFont);
        lp.setSpacingAfter(4);
        Paragraph vp = new Paragraph(value, vFont);

        cell.addElement(lp);
        cell.addElement(vp);
        table.addCell(cell);
    }

    // ── Table header row ───────────────────────────────────────────────────────
    private void addTableHeader(PdfPTable table, String... headers) {
        Font hFont = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD, BaseColor.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, hFont));
            cell.setBackgroundColor(HEADER_BG);
            cell.setPadding(8);
            cell.setBorderColor(new BaseColor(51, 65, 85));
            cell.setBorderWidth(0.5f);
            table.addCell(cell);
        }
    }

    // ── Data row ───────────────────────────────────────────────────────────────
    private void addDataRow(PdfPTable table, boolean alt, String... cells) {
        Font dFont = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL,
                new BaseColor(30, 41, 59));
        BaseColor bg = alt ? ROW_ALT : ROW_WHITE;
        for (String c : cells) {
            PdfPCell cell = new PdfPCell(new Phrase(c, dFont));
            cell.setBackgroundColor(bg);
            cell.setPadding(7);
            cell.setBorderColor(new BaseColor(226, 232, 240));
            cell.setBorderWidth(0.4f);
            table.addCell(cell);
        }
    }

    // ── Section title ──────────────────────────────────────────────────────────
    private Paragraph sectionTitle(String text) {
        Font f = new Font(Font.FontFamily.HELVETICA, 11, Font.BOLD, DARK_BG);
        Paragraph p = new Paragraph(text, f);
        p.setSpacingBefore(8);
        p.setSpacingAfter(6);
        return p;
    }

    private String formatINR(double amount) {
        return String.format("₹%,.2f", amount);
    }

    // ── Page border decoration ─────────────────────────────────────────────────
    static class PageBorderEvent extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            cb.setColorStroke(new BaseColor(245, 166, 35));
            cb.setLineWidth(2f);
            cb.rectangle(20, 20, document.getPageSize().getWidth() - 40,
                    document.getPageSize().getHeight() - 40);
            cb.stroke();

            // Page number
            Font pf = new Font(Font.FontFamily.HELVETICA, 8, Font.NORMAL,
                    new BaseColor(148, 163, 184));
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase("Page " + writer.getPageNumber(), pf),
                    document.getPageSize().getWidth() / 2, 30, 0);
        }
    }
}
