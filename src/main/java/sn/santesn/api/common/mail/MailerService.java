package sn.santesn.api.common.mail;

import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import sn.santesn.api.common.AppEnv;

/**
 * Envoi d'emails SMTP (mêmes variables que l'API Node : SMTP_* ou MAIL_*).
 * Si le SMTP n'est pas configuré, aucun email n'est envoyé et la raison est renvoyée.
 */
@Service
public class MailerService {

    private static final Logger log = LoggerFactory.getLogger(MailerService.class);

    public record MailSendResult(boolean sent, String reason) {}

    private final JavaMailSenderImpl sender;
    private final String from;
    private boolean warnedMissingSmtp = false;

    public MailerService(AppEnv env) {
        String host = env.first("SMTP_HOST", "MAIL_HOST");
        String portRaw = env.first("SMTP_PORT", "MAIL_PORT");
        String user = env.first("SMTP_USER", "MAIL_USERNAME");
        String pass = env.first("SMTP_PASS", "MAIL_PASSWORD");
        int port = -1;
        try { port = portRaw == null ? -1 : Integer.parseInt(portRaw); } catch (NumberFormatException ignored) { }

        if (host == null || user == null || pass == null || port <= 0) {
            this.sender = null;
            this.from = null;
            return;
        }
        String secureFromEnv = env.get("SMTP_SECURE");
        String encryption = env.get("MAIL_ENCRYPTION");
        boolean secure = secureFromEnv != null && !secureFromEnv.isEmpty() ? "true".equals(secureFromEnv)
                : encryption != null && !encryption.isEmpty() ? "ssl".equalsIgnoreCase(encryption)
                : port == 465;

        JavaMailSenderImpl s = new JavaMailSenderImpl();
        s.setHost(host);
        s.setPort(port);
        s.setUsername(user);
        s.setPassword(pass);
        s.setDefaultEncoding("UTF-8");
        Properties props = s.getJavaMailProperties();
        props.put("mail.smtp.auth", "true");
        int timeout = env.getInt("MAIL_TIMEOUT", 15000);
        props.put("mail.smtp.connectiontimeout", String.valueOf(timeout));
        props.put("mail.smtp.timeout", String.valueOf(timeout));
        if (secure) {
            props.put("mail.smtp.ssl.enable", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
        }
        this.sender = s;

        String fromAddress = env.get("MAIL_FROM_ADDRESS");
        String fromName = env.get("MAIL_FROM_NAME");
        String byParts = fromAddress != null && !fromAddress.isEmpty()
                ? (fromName != null && !fromName.isEmpty() ? fromName + " <" + fromAddress + ">" : fromAddress) : "";
        String explicit = env.get("MAIL_FROM");
        this.from = explicit != null && !explicit.isEmpty() ? explicit : !byParts.isEmpty() ? byParts : user;
    }

    private boolean ensureConfigured() {
        if (sender != null) return true;
        if (!warnedMissingSmtp) {
            log.warn("[Mail] SMTP non configuré. Aucun email sortant ne sera envoyé.");
            warnedMissingSmtp = true;
        }
        return false;
    }

    public MailSendResult send(String to, String subject, String text, String html) {
        if (!ensureConfigured()) return new MailSendResult(false, "SMTP_NOT_CONFIGURED");
        try {
            MimeMessage msg = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(text, html);
            sender.send(msg);
            return new MailSendResult(true, null);
        } catch (Exception e) {
            log.error("[Mail] Échec de l'envoi de l'email", e);
            return new MailSendResult(false, "SMTP_SEND_FAILED");
        }
    }

    public MailSendResult sendPasswordResetEmail(String to, String resetLink, int expiresInMinutes) {
        String text = String.join("\n",
                "Vous avez demandé la réinitialisation de votre mot de passe.",
                "Ce lien est valide pendant " + expiresInMinutes + " minutes.",
                "",
                "Lien: " + resetLink,
                "",
                "Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.");
        String html = "<p>Vous avez demandé la réinitialisation de votre mot de passe.</p>"
                + "<p>Ce lien est valide pendant <strong>" + expiresInMinutes + " minutes</strong>.</p>"
                + "<p><a href=\"" + resetLink + "\">Réinitialiser mon mot de passe</a></p>"
                + "<p>Si vous n'êtes pas à l'origine de cette demande, ignorez cet email.</p>";
        return send(to, "Réinitialisation de votre mot de passe - Santé SN", text, html);
    }
}
