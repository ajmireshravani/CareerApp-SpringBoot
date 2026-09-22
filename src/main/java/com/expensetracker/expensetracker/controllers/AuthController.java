package com.expensetracker.expensetracker.controllers;

import com.expensetracker.expensetracker.models.User;
import com.expensetracker.expensetracker.services.EmailService;
import com.expensetracker.expensetracker.services.OtpService;
import com.expensetracker.expensetracker.services.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Controller
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpService otpService;
    private final EmailService emailService;
    private final AuthenticationManager authenticationManager;

    public AuthController(UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          OtpService otpService,
                          EmailService emailService,
                          AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpService = otpService;
        this.emailService = emailService;
        this.authenticationManager = authenticationManager;
    }

    // ── Root redirect ─────────────────────────────────────────────────────────
    @GetMapping("/")
    public String root(Authentication authentication) {
        if (isLoggedIn(authentication)) return "redirect:/dashboard";
        return "redirect:/welcome";
    }

    @GetMapping("/welcome")
    public String landingPage(Authentication authentication) {
        if (isLoggedIn(authentication)) return "redirect:/dashboard";
        return "landing";
    }

    // ── Login page (GET) ──────────────────────────────────────────────────────
    @GetMapping("/login")
    public String loginPage(Authentication authentication) {
        if (isLoggedIn(authentication)) return "redirect:/dashboard";
        return "login";
    }

    // ── STEP 1: Login form submits here — validate credentials + send OTP ─────
    @PostMapping("/pre-login")
    public String preLogin(@RequestParam String email,
                           @RequestParam String password,
                           HttpSession session,
                           Model model) {

        // Find user by email
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            model.addAttribute("error", "Invalid email or password.");
            return "login";
        }

        // Credentials valid — generate and send OTP
        String otp = otpService.generateOtp();
        otpService.assignOtp(user, otp);
        userRepository.save(user);

        // Store email in session (not authenticated yet)
        session.setAttribute("PRE_AUTH_EMAIL", email);
        session.setAttribute("OTP_PENDING", true);

        // Send OTP email (falls back to console if mail not configured)
        emailService.sendOtpEmail(email, otp, user.getFullName());

        return "redirect:/verify-otp";
    }

    // ── STEP 2: OTP verification page (GET) ──────────────────────────────────
    @GetMapping("/verify-otp")
    public String verifyOtpPage(HttpSession session, Model model, Authentication authentication) {
        if (isLoggedIn(authentication)) return "redirect:/dashboard";

        String email  = (String)  session.getAttribute("PRE_AUTH_EMAIL");
        Boolean pending = (Boolean) session.getAttribute("OTP_PENDING");

        if (email == null || !Boolean.TRUE.equals(pending)) {
            return "redirect:/login";
        }

        model.addAttribute("maskedEmail", maskEmail(email));
        return "verify-otp";
    }

    // ── STEP 2: OTP verification (POST) ──────────────────────────────────────
    @PostMapping("/verify-otp")
    public String verifyOtp(@RequestParam String otp,
                            HttpSession session,
                            Model model,
                            HttpServletRequest request) {

        String email = (String) session.getAttribute("PRE_AUTH_EMAIL");
        if (email == null) return "redirect:/login";

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) return "redirect:/login";

        if (!otpService.isOtpValid(user, otp)) {
            model.addAttribute("error", "Invalid or expired OTP. Please try again.");
            model.addAttribute("maskedEmail", maskEmail(email));
            return "verify-otp";
        }

        // OTP valid — clear it
        otpService.clearOtp(user);
        userRepository.save(user);

        // Now fully authenticate with Spring Security
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(
                        email, null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );
        SecurityContext sc = SecurityContextHolder.createEmptyContext();
        sc.setAuthentication(authToken);
        SecurityContextHolder.setContext(sc);
        request.getSession(true).setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, sc
        );

        // Clean session markers
        session.removeAttribute("PRE_AUTH_EMAIL");
        session.removeAttribute("OTP_PENDING");

        return "redirect:/dashboard";
    }

    // ── Resend OTP ────────────────────────────────────────────────────────────
    @PostMapping("/resend-otp")
    public String resendOtp(HttpSession session) {
        String email = (String) session.getAttribute("PRE_AUTH_EMAIL");
        if (email == null) return "redirect:/login";

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) return "redirect:/login";

        String otp = otpService.generateOtp();
        otpService.assignOtp(user, otp);
        userRepository.save(user);
        emailService.sendOtpEmail(email, otp, user.getFullName());

        return "redirect:/verify-otp?resent=true";
    }

    // ── Register ──────────────────────────────────────────────────────────────
    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("user", new User());
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(@ModelAttribute("user") User user, Model model) {
        if (userRepository.findByEmail(user.getEmail()).isPresent()) {
            model.addAttribute("error", "Email is already registered");
            return "register";
        }
        if (!user.getPassword().equals(user.getConfirmPassword())) {
            model.addAttribute("error", "Passwords do not match");
            return "register";
        }
        if (user.getPassword().length() < 6) {
            model.addAttribute("error", "Password must be at least 6 characters long");
            return "register";
        }
        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(user.getFullName());
        }
        if (user.getFullName() == null || user.getFullName().isBlank()) {
            model.addAttribute("error", "Full Name is required");
            return "register";
        }
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userRepository.save(user);
        return "redirect:/login?registered=true";
    }

    // ── Forgot / Reset Password ───────────────────────────────────────────────
    @GetMapping("/forgot-password")
    public String forgotPasswordPage() { return "forgot-password"; }

    @PostMapping("/forgot-password")
    public String processForgotPassword(@RequestParam String email, Model model) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            model.addAttribute("error", "Email not registered");
            return "forgot-password";
        }
        String token = UUID.randomUUID().toString();
        user.setResetToken(token);
        user.setTokenExpiry(LocalDateTime.now().plusMinutes(30));
        userRepository.save(user);
        System.out.println("Password Reset Link: http://localhost:8080/reset-password?token=" + token);
        model.addAttribute("message", "Password reset link sent to your email");
        return "forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage(@RequestParam String token, Model model) {
        User user = userRepository.findByResetToken(token).orElse(null);
        if (user == null || user.getTokenExpiry().isBefore(LocalDateTime.now())) {
            model.addAttribute("error", "Invalid or expired token");
            return "login";
        }
        model.addAttribute("token", token);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String processResetPassword(@RequestParam String token,
                                       @RequestParam String password,
                                       @RequestParam String confirmPassword,
                                       Model model) {
        User user = userRepository.findByResetToken(token).orElse(null);
        if (user == null || user.getTokenExpiry().isBefore(LocalDateTime.now())) {
            model.addAttribute("error", "Invalid or expired token");
            return "login";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Passwords do not match");
            model.addAttribute("token", token);
            return "reset-password";
        }
        user.setPassword(passwordEncoder.encode(password));
        user.setResetToken(null);
        user.setTokenExpiry(null);
        userRepository.save(user);
        return "redirect:/login?reset=true";
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private boolean isLoggedIn(Authentication auth) {
        return auth != null && auth.isAuthenticated()
                && !auth.getPrincipal().equals("anonymousUser");
    }

    private String maskEmail(String email) {
        if (email == null) return "";
        int at = email.indexOf('@');
        if (at <= 2) return email;
        return email.substring(0, 2) + "****" + email.substring(at);
    }
}
