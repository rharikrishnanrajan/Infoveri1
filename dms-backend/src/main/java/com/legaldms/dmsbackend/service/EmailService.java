package com.legaldms.dmsbackend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;
    private final String frontendUrl;
    private final String smtpHost;
    private final boolean logOnly;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.from:no-reply@infoveri.local}") String fromAddress,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.mail.log-only:true}") boolean logOnly) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
        this.frontendUrl = frontendUrl.endsWith("/") ? frontendUrl.substring(0, frontendUrl.length() - 1) : frontendUrl;
        this.smtpHost = smtpHost;
        this.logOnly = logOnly;
    }

    public void sendInviteEmail(String toEmail, String fullName, String rawToken) {
        String link = frontendUrl + "/reset-password?token=" + rawToken;
        if (shouldLogOnly()) {
            log.info("Invite set-password link for {}: {}", toEmail, link);
            return;
        }
        String subject = "You have been invited to Infoveri";
        String safeName = HtmlUtils.htmlEscape(fullName == null ? "" : fullName);
        String text = "Hello " + (fullName == null ? "" : fullName) + ",\n\n"
                + "An account has been created for you on Infoveri.\n"
                + "Set your password using the link below (valid for 24 hours):\n" + link + "\n";
        String html = "<p>Hello " + safeName + ",</p>"
                + "<p>An account has been created for you on <strong>Infoveri</strong>.</p>"
                + "<p><a href=\"" + HtmlUtils.htmlEscape(link) + "\">Set your password</a> (valid for 24 hours).</p>";
        send(toEmail, subject, text, html);
    }

    public void sendPasswordResetEmail(String toEmail, String fullName, String rawToken) {
        String link = frontendUrl + "/reset-password?token=" + rawToken;
        if (shouldLogOnly()) {
            log.info("Password reset link for {}: {}", toEmail, link);
            return;
        }
        String subject = "Infoveri password reset";
        String safeName = HtmlUtils.htmlEscape(fullName == null ? "" : fullName);
        String text = "Hello " + (fullName == null ? "" : fullName) + ",\n\n"
                + "Use the link below to reset your Infoveri password (valid for 30 minutes):\n" + link + "\n";
        String html = "<p>Hello " + safeName + ",</p>"
                + "<p>Use the link below to reset your Infoveri password (valid for 30 minutes):</p>"
                + "<p><a href=\"" + HtmlUtils.htmlEscape(link) + "\">Reset password</a></p>";
        send(toEmail, subject, text, html);
    }

    private boolean shouldLogOnly() {
        return logOnly || smtpHost == null || smtpHost.isBlank() || mailSenderProvider.getIfAvailable() == null;
    }

    private void send(String to, String subject, String text, String html) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.warn("JavaMailSender is not configured; skipping email to {}", to);
            return;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, html);
            sender.send(message);
        } catch (MessagingException ex) {
            log.error("Failed to send email to {}: {}", to, ex.getMessage());
        }
    }
}
