package com.roadflow.service;

import com.roadflow.exception.ApiException;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * Sends the v1.2 account emails (verification + password reset) via Jakarta
 * Mail (the API Spring Mail wraps), configured ONLY from environment
 * variables (see application.properties / .env.example: SMTP_HOST, SMTP_PORT,
 * SMTP_USERNAME, SMTP_PASSWORD, SMTP_FROM, with MAIL_* aliases).
 *
 * Why Jakarta Mail directly instead of spring-boot-starter-mail: Maven
 * Central is unreachable from this build sandbox (connection reset on every
 * new-artifact download), so the starter — and its spring-context-support —
 * cannot be fetched here. The cached jakarta.mail-api + Angus Mail jars are
 * used instead. Same env-var config, same 503-on-failure contract; swapping
 * in the starter later is a contained change (pom + this class only).
 *
 * Honest-failure contract: when SMTP is unconfigured (no host / no sender
 * address) or a send throws, this throws ApiException 503 and logs the
 * failure. It NEVER reports success for an email that was not sent; the
 * account stays unverified and the user/admin can retry (resend endpoint)
 * or use the admin manual-verify fallback.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    @Value("${spring.mail.host:}")
    private String host;

    @Value("${spring.mail.port:587}")
    private int port;

    @Value("${spring.mail.username:}")
    private String username;

    @Value("${spring.mail.password:}")
    private String password;

    /** Sender address; falls back to the SMTP username when unset. */
    @Value("${app.mail.from:}")
    private String from;

    @Value("${app.mail.frontend-url:http://localhost:4000}")
    private String frontendUrl;

    /** True only when an SMTP host and a sender address are configured. */
    public boolean isConfigured() {
        return host != null && !host.isBlank() && !resolveFrom().isBlank();
    }

    public void sendVerificationEmail(String toEmail, String fullName, String rawToken) {
        String link = frontendUrl + "/verify?token=" + rawToken;
        String body = "Hi " + fullName + ",\n\n"
                + "Thanks for registering on RoadFlow. Please verify your email address by opening this link:\n\n"
                + link + "\n\n"
                + "The link expires in 24 hours. After verification, an admin still needs to approve your account "
                + "before you can sign in.\n\n"
                + "If you did not register, please ignore this email.\n\n"
                + "— RoadFlow";
        send(toEmail, "Verify your RoadFlow email address", body);
        log.info("Verification email sent to {}", toEmail);
    }

    public void sendPasswordResetEmail(String toEmail, String fullName, String rawToken) {
        String link = frontendUrl + "/reset-password?token=" + rawToken;
        String body = "Hi " + fullName + ",\n\n"
                + "You requested a password reset for your RoadFlow account. Open this link to set a new password:\n\n"
                + link + "\n\n"
                + "The link expires in 1 hour. If you did not request this, please ignore this email — "
                + "your password will not change.\n\n"
                + "— RoadFlow";
        send(toEmail, "Reset your RoadFlow password", body);
        log.info("Password-reset email sent to {}", toEmail);
    }

    private void send(String toEmail, String subject, String body) {
        if (host == null || host.isBlank()) {
            log.error("SMTP not configured (no SMTP_HOST); cannot email {}", toEmail);
            throw ApiException.serviceUnavailable(
                    "Email service is not configured on the server. Please ask an admin to verify your account manually.");
        }
        String fromAddress = resolveFrom();
        if (fromAddress.isBlank()) {
            log.error("SMTP sender address not configured (SMTP_FROM / SMTP_USERNAME); cannot email {}", toEmail);
            throw ApiException.serviceUnavailable(
                    "Email service is not configured on the server. Please ask an admin to verify your account manually.");
        }
        try {
            MimeMessage msg = new MimeMessage(buildSession());
            msg.setFrom(new InternetAddress(fromAddress));
            msg.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            msg.setSubject(subject);
            msg.setText(body);
            deliver(msg);
        } catch (MessagingException e) {
            log.error("Failed to send email to {}: {}", toEmail, e.getMessage());
            throw ApiException.serviceUnavailable(
                    "Could not send the email right now. Your account was saved — please try resending, or ask an admin to verify your account manually.");
        }
    }

    private Session buildSession() {
        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", String.valueOf(port));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.connectiontimeout", "20000");
        props.put("mail.smtp.timeout", "20000");
        if (username != null && !username.isBlank()) {
            return Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password != null ? password : "");
                }
            });
        }
        return Session.getInstance(props);
    }

    /**
     * Seam for tests: subclasses override to capture the message instead of
     * sending it. Production path is a plain Transport.send.
     */
    protected void deliver(Message msg) throws MessagingException {
        Transport.send(msg);
    }

    private String resolveFrom() {
        if (from != null && !from.isBlank()) return from;
        return username != null ? username : "";
    }
}
