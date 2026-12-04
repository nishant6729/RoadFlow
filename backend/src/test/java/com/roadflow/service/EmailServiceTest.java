package com.roadflow.service;

import com.roadflow.exception.ApiException;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EmailService tests. No test here sends a real email: a test subclass
 * overrides deliver() to capture the MimeMessage that WOULD be sent.
 */
class EmailServiceTest {

    /** Captures messages instead of calling Transport.send. */
    private static class CapturingEmailService extends EmailService {
        final List<MimeMessage> sent = new ArrayList<>();
        RuntimeException failure;

        @Override
        protected void deliver(Message msg) throws MessagingException {
            if (failure != null) throw new MessagingException("SMTP down");
            sent.add((MimeMessage) msg);
        }
    }

    private CapturingEmailService serviceWithHost(String host) {
        CapturingEmailService s = new CapturingEmailService();
        ReflectionTestUtils.setField(s, "host", host);
        ReflectionTestUtils.setField(s, "port", 587);
        ReflectionTestUtils.setField(s, "username", "noreply@roadflow.in");
        ReflectionTestUtils.setField(s, "password", "secret");
        ReflectionTestUtils.setField(s, "from", "noreply@roadflow.in");
        ReflectionTestUtils.setField(s, "frontendUrl", "http://localhost:4000");
        return s;
    }

    @Test
    void verificationEmailContainsLinkWithToken() throws Exception {
        CapturingEmailService s = serviceWithHost("smtp.example.com");
        s.sendVerificationEmail("new@roadflow.in", "New User", "raw-token-123");
        assertEquals(1, s.sent.size());
        MimeMessage msg = s.sent.get(0);
        assertEquals("new@roadflow.in", msg.getRecipients(Message.RecipientType.TO)[0].toString());
        assertTrue(msg.getSubject().contains("Verify"));
        assertTrue(((String) msg.getContent()).contains("http://localhost:4000/verify?token=raw-token-123"),
                "body was: " + msg.getContent());
    }

    @Test
    void resetEmailContainsLinkWithToken() throws Exception {
        CapturingEmailService s = serviceWithHost("smtp.example.com");
        s.sendPasswordResetEmail("eng1@roadflow.in", "Arjun", "reset-token-9");
        assertEquals(1, s.sent.size());
        assertTrue(((String) s.sent.get(0).getContent())
                .contains("http://localhost:4000/reset-password?token=reset-token-9"));
    }

    @Test
    void unconfiguredSmtpFailsHonestlyWith503() {
        CapturingEmailService s = serviceWithHost("");
        ApiException ex = assertThrows(ApiException.class,
                () -> s.sendVerificationEmail("new@roadflow.in", "New User", "tok"));
        assertEquals(503, ex.getStatus().value());
        assertTrue(s.sent.isEmpty());
    }

    @Test
    void sendFailureFailsHonestlyWith503() {
        CapturingEmailService s = serviceWithHost("smtp.example.com");
        s.failure = new RuntimeException("boom");
        ApiException ex = assertThrows(ApiException.class,
                () -> s.sendVerificationEmail("new@roadflow.in", "New User", "tok"));
        assertEquals(503, ex.getStatus().value());
        assertTrue(s.sent.isEmpty());
    }

    @Test
    void isConfiguredReflectsHostAndFrom() {
        assertTrue(serviceWithHost("smtp.example.com").isConfigured());
        assertFalse(serviceWithHost("").isConfigured());
    }
}
