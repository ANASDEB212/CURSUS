package com.est.grademanagement.service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromAddress;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public void sendPasswordResetCode(String email, String token) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress.isBlank() ? "noreply@localhost" : fromAddress);
        message.setTo(email);
        message.setSubject("Réinitialisation du mot de passe — EST Ibn Zohr");
        message.setText("Saisissez ce code dans l’application pour choisir un nouveau mot de passe. "
                + "Ce code est valable une heure.\n\n" + token);
        mailSender.send(message);
    }

    @Async
    public void sendTeacherWelcomeEmail(String toEmail, String fullName, String username, String rawPassword) {
        try {
            doSend(toEmail, fullName, username, rawPassword, "enseignant");
            log.info("Welcome email sent to teacher {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send welcome email to {}: {}", toEmail, e.getMessage(), e);
        }
    }

    @Async
    public void sendStudentWelcomeEmail(String toEmail, String fullName, String username, String rawPassword) {
        try {
            doSend(toEmail, fullName, username, rawPassword, "étudiant");
            log.info("Welcome email sent to student {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send welcome email to {}: {}", toEmail, e.getMessage(), e);
        }
    }

    /** Used by the diagnostic endpoint — throws on failure so the caller can return the error. */
    public String testSend(String toEmail) throws Exception {
        doSend(toEmail, "Test Enseignant", "testuser", "MotDePasseTest123!", "enseignant");
        return "Email envoyé avec succès à " + toEmail;
    }

    private void doSend(String toEmail, String fullName, String username, String rawPassword, String roleLabel) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(fromAddress);
        helper.setTo(toEmail);
        helper.setSubject("Bienvenue sur la plateforme de gestion des notes — EST Ibn Zohr");
        helper.setText(buildWelcomeHtml(fullName, username, rawPassword, roleLabel), true);
        mailSender.send(message);
    }

    private String buildWelcomeHtml(String fullName, String username, String rawPassword, String roleLabel) {
        return """
            <!DOCTYPE html>
            <html lang="fr">
            <head>
              <meta charset="UTF-8"/>
              <style>
                body{font-family:Arial,sans-serif;background:#f5f5f5;margin:0;padding:0}
                .wrap{max-width:560px;margin:40px auto;background:#fff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,.12)}
                .hdr{background:#1677ff;color:#fff;padding:28px 32px}
                .hdr h1{margin:0;font-size:20px;font-weight:700}
                .hdr p{margin:4px 0 0;font-size:13px;opacity:.85}
                .bdy{padding:28px 32px;color:#333}
                .bdy p{line-height:1.65;margin:0 0 12px}
                .creds{background:#f0f5ff;border:1px solid #adc6ff;border-radius:6px;padding:18px 22px;margin:20px 0}
                .creds table{width:100%%;border-collapse:collapse}
                .creds td{padding:7px 0;font-size:14px}
                .creds td:first-child{color:#555;width:160px}
                .creds td:last-child{font-weight:700;color:#1677ff;letter-spacing:.4px}
                .btn{display:inline-block;margin-top:4px;padding:12px 28px;background:#1677ff;color:#fff;text-decoration:none;border-radius:6px;font-size:14px;font-weight:700}
                .warn{background:#fff7e6;border-left:4px solid #fa8c16;padding:14px 16px;margin-top:22px;border-radius:0 6px 6px 0;font-size:13px;color:#874d00;line-height:1.6}
                .ftr{padding:14px 32px;background:#fafafa;border-top:1px solid #f0f0f0;font-size:11px;color:#aaa}
              </style>
            </head>
            <body>
              <div class="wrap">
                <div class="hdr">
                  <h1>Bienvenue sur la plateforme de gestion des notes</h1>
                  <p>École Supérieure de Technologie — Agadir · EST Ibn Zohr</p>
                </div>
                <div class="bdy">
                  <p>Bonjour <strong>%s</strong>,</p>
                  <p>
                    Un compte %s a été créé pour vous sur la plateforme de gestion des notes.
                    Voici vos identifiants de connexion :
                  </p>
                  <div class="creds">
                    <table>
                      <tr>
                        <td>Nom d'utilisateur :</td>
                        <td>%s</td>
                      </tr>
                      <tr>
                        <td>Mot de passe temporaire :</td>
                        <td>%s</td>
                      </tr>
                      <tr>
                        <td>Accès :</td>
                        <td><a href="%s" style="color:#1677ff">%s</a></td>
                      </tr>
                    </table>
                  </div>
                  <a href="%s" class="btn">Se connecter maintenant</a>
                  <div class="warn">
                    <strong>⚠ Mot de passe temporaire</strong><br/>
                    Pour sécuriser votre compte, veuillez modifier ce mot de passe dès votre première
                    connexion en accédant à <em>Profil → Changer le mot de passe</em>.
                    Ne partagez jamais vos identifiants.
                  </div>
                </div>
                <div class="ftr">
                  Cet e-mail a été envoyé automatiquement par le système de gestion des notes de l'EST Ibn Zohr.
                  Veuillez ne pas y répondre directement.
                </div>
              </div>
            </body>
            </html>
            """.formatted(HtmlUtils.htmlEscape(fullName), roleLabel, HtmlUtils.htmlEscape(username),
                HtmlUtils.htmlEscape(rawPassword), HtmlUtils.htmlEscape(frontendUrl),
                HtmlUtils.htmlEscape(frontendUrl), HtmlUtils.htmlEscape(frontendUrl));
    }
}
