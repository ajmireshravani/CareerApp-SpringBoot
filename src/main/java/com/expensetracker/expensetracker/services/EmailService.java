package com.expensetracker.expensetracker.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import jakarta.mail.internet.MimeMessage;

import java.util.Properties;

@Service
public class EmailService {

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:NOT_SET}")
    private String mailUsername;

    @Value("${spring.mail.password:NOT_SET}")
    private String mailPassword;

    public void sendOtpEmail(String toEmail, String otp, String userName) {

        boolean mailConfigured = !mailUsername.equals("NOT_SET")
                && !mailUsername.equals("YOUR_GMAIL@gmail.com")
                && !mailPassword.equals("NOT_SET")
                && !mailPassword.equals("PASTE_YOUR_16_CHAR_APP_PASSWORD_HERE")
                && !mailUsername.isBlank()
                && !mailPassword.isBlank();

        if (!mailConfigured) {
            printOtpToConsole(toEmail, userName, otp);
            return;
        }

        try {
            // Build a fresh sender with SSL trust-all to bypass PKIX errors
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost("smtp.gmail.com");
            sender.setPort(465);
            sender.setUsername(mailUsername);
            sender.setPassword(mailPassword);

            Properties props = sender.getJavaMailProperties();
            props.put("mail.transport.protocol", "smtp");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.trust", "*");             // trust all — fixes PKIX
            props.put("mail.smtp.ssl.checkserveridentity", "false");
            props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.put("mail.smtp.socketFactory.fallback", "false");
            props.put("mail.smtp.connectiontimeout", "10000");
            props.put("mail.smtp.timeout", "10000");
            props.put("mail.smtp.writetimeout", "10000");
            props.put("mail.debug", "false");

            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(toEmail);
            helper.setFrom(mailUsername);
            helper.setSubject("Your Expense Tracker Login OTP — " + otp);
            helper.setText(buildHtml(userName, otp), true);

            sender.send(message);
            System.out.println(">> OTP email sent successfully to: " + toEmail);

        } catch (Exception e) {
            System.err.println("Failed to send OTP email: " + e.getMessage());
            System.out.println(">> Falling back to console OTP:");
            printOtpToConsole(toEmail, userName, otp);
        }
    }

    private void printOtpToConsole(String email, String name, String otp) {
        System.out.println("\n╔══════════════════════════════════════════╗");
        System.out.println(  "║        EXPENSE TRACKER — OTP CODE        ║");
        System.out.println(  "╠══════════════════════════════════════════╣");
        System.out.printf(   "║  To    : %-33s║%n", email);
        System.out.printf(   "║  User  : %-33s║%n", name);
        System.out.printf(   "║  OTP   : %-33s║%n", otp);
        System.out.println(  "║  Valid : 5 minutes                       ║");
        System.out.println(  "╚══════════════════════════════════════════╝\n");
    }

    private String buildHtml(String userName, String otp) {
        return """
            <div style="font-family:'Inter',Arial,sans-serif;max-width:480px;margin:0 auto;
                        background:#0a0a0a;border-radius:16px;overflow:hidden;border:1px solid #1f1f1f;">
              <div style="background:linear-gradient(135deg,#1e293b,#0f172a);padding:32px 36px 24px;">
                <div style="margin-bottom:20px;">
                  <span style="font-size:1.2rem;font-weight:900;color:#fff;">&#8377; Expense Tracker</span>
                </div>
                <h2 style="color:#fff;font-size:1.4rem;font-weight:800;margin:0 0 8px;">Your Login OTP</h2>
                <p style="color:rgba(255,255,255,0.5);font-size:0.88rem;margin:0;">
                  Hi %s, use the code below to complete your login.
                </p>
              </div>
              <div style="padding:32px 36px;background:#111;">
                <div style="background:#1a1a1a;border:2px solid #f5a623;border-radius:14px;
                            padding:28px;text-align:center;margin-bottom:24px;">
                  <div style="font-size:3rem;font-weight:900;letter-spacing:14px;
                              color:#f5a623;font-family:monospace;">%s</div>
                  <div style="font-size:0.78rem;color:rgba(255,255,255,0.35);margin-top:12px;">
                    Valid for 5 minutes only. Do not share this code.
                  </div>
                </div>
                <p style="color:rgba(255,255,255,0.4);font-size:0.82rem;line-height:1.6;margin:0;">
                  If you did not request this OTP, please ignore this email.
                </p>
              </div>
              <div style="padding:16px 36px;background:#0d0d0d;border-top:1px solid #1f1f1f;">
                <p style="color:rgba(255,255,255,0.2);font-size:0.75rem;margin:0;text-align:center;">
                  &copy; 2025 Expense Tracker. Track smarter.
                </p>
              </div>
            </div>
            """.formatted(userName, otp);
    }

    // ── Send PDF report via email ──────────────────────────────────────────────
    public void sendReportEmail(String toEmail, String userName,
                                byte[] pdfBytes, String reportTitle, String fileName) {
        boolean mailConfigured = !mailUsername.equals("NOT_SET")
                && !mailUsername.equals("YOUR_GMAIL@gmail.com")
                && !mailPassword.equals("NOT_SET")
                && !mailPassword.equals("PASTE_YOUR_16_CHAR_APP_PASSWORD_HERE")
                && !mailUsername.isBlank() && !mailPassword.isBlank();

        if (!mailConfigured) {
            System.out.println("\n>> Mail not configured — report generated but not emailed.");
            System.out.println(">> Report: " + reportTitle + " | Size: " + pdfBytes.length + " bytes");
            return;
        }
        try {
            JavaMailSenderImpl sender = buildSender();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(toEmail);
            helper.setFrom(mailUsername);
            helper.setSubject("Your Expense Tracker Report — " + reportTitle);
            String html = """
                <div style="font-family:'Inter',Arial,sans-serif;max-width:520px;margin:0 auto;
                            background:#0a0a0a;border-radius:16px;overflow:hidden;border:1px solid #1f1f1f;">
                  <div style="background:linear-gradient(135deg,#1e293b,#0f172a);padding:28px 32px 20px;">
                    <span style="font-size:1.15rem;font-weight:900;color:#fff;">&#8377; Expense Tracker</span>
                    <h2 style="color:#fff;font-size:1.3rem;font-weight:800;margin:16px 0 6px;">Your Report is Ready</h2>
                    <p style="color:rgba(255,255,255,0.5);font-size:0.88rem;margin:0;">
                      Hi %s, find your <strong style="color:#f5a623;">%s</strong> attached as a PDF.
                    </p>
                  </div>
                  <div style="padding:24px 32px;background:#111;">
                    <div style="background:#1a1a1a;border-left:4px solid #f5a623;border-radius:8px;
                                padding:16px 20px;margin-bottom:20px;">
                      <div style="font-size:0.78rem;color:rgba(255,255,255,0.35);margin-bottom:6px;">ATTACHED FILE</div>
                      <div style="font-size:0.92rem;font-weight:700;color:#f5a623;">📄 %s</div>
                    </div>
                    <p style="color:rgba(255,255,255,0.4);font-size:0.82rem;line-height:1.6;margin:0;">
                      Generated automatically by Expense Tracker.
                    </p>
                  </div>
                  <div style="padding:14px 32px;background:#0d0d0d;border-top:1px solid #1f1f1f;">
                    <p style="color:rgba(255,255,255,0.2);font-size:0.75rem;margin:0;text-align:center;">
                      &copy; 2025 Expense Tracker.
                    </p>
                  </div>
                </div>
                """.formatted(userName, reportTitle, fileName);
            helper.setText(html, true);
            helper.addAttachment(fileName, new ByteArrayResource(pdfBytes), "application/pdf");
            sender.send(message);
            System.out.println(">> Report email sent to: " + toEmail);
        } catch (Exception e) {
            throw new RuntimeException("Failed to send report email: " + e.getMessage(), e);
        }
    }

    private JavaMailSenderImpl buildSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("smtp.gmail.com");
        sender.setPort(465);
        sender.setUsername(mailUsername);
        sender.setPassword(mailPassword);
        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", "true");
        props.put("mail.smtp.ssl.trust", "*");
        props.put("mail.smtp.ssl.checkserveridentity", "false");
        props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
        props.put("mail.smtp.socketFactory.fallback", "false");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "10000");
        props.put("mail.smtp.writetimeout", "10000");
        return sender;
    }
}
