package com.smart.attendance.service;

import com.smart.attendance.model.Attendance;
import com.smart.attendance.model.Session;
import com.smart.attendance.repository.AttendanceRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final JavaMailSender mailSender;
    private final AttendanceRepository attendanceRepository;

    public EmailService(JavaMailSender mailSender, AttendanceRepository attendanceRepository) {
        this.mailSender = mailSender;
        this.attendanceRepository = attendanceRepository;
    }

    // ── Session summary (HTML, async) ──────────────────────────────────────

    /**
     * Sends a rich HTML session summary to the teacher after a session ends.
     * Runs asynchronously so it doesn't block the HTTP response.
     */
    @Async
    public void sendSessionSummaryEmail(Session session, String teacherEmail) {
        try {
            List<Attendance> records =
                    attendanceRepository.findBySessionIdOrderByStudentName(session.getId());

            long present    = records.stream().filter(a -> "PRESENT".equalsIgnoreCase(a.getFinalStatus())).count();
            long absent     = records.size() - present;
            long late       = records.stream().filter(Attendance::isLateSubmission).count();
            long ipFlag     = records.stream().filter(Attendance::isIpMismatch).count();
            long overridden = records.stream().filter(a -> a.getOverriddenBy() != null).count();

            String subject = "Session Summary – " + session.getSubject()
                    + " | " + session.getBatch()
                    + " | " + (session.getEndTime() != null ? session.getEndTime().format(FMT) : "");

            sendHtml(teacherEmail, subject,
                    buildSessionHtml(session, records, present, absent, late, ipFlag, overridden));

            log.info("Session summary email sent to {} for session {}", teacherEmail, session.getId());

        } catch (Exception e) {
            log.error("Failed to send session summary email: {}", e.getMessage(), e);
        }
    }

    // ── Student alert emails (plain text, async) ───────────────────────────

    /**
     * Notifies a student they were marked absent for a class.
     */
    @Async
    public void sendAbsenceAlert(String toEmail, String studentName, String subject, String date) {
        String body = "Dear " + studentName + ",\n\n"
                + "You were marked absent for " + subject + " on " + date + ".\n\n"
                + "If this is incorrect, please submit a correction request through the Smart Attendance portal.\n\n"
                + "Regards,\nSmart Attendance System";

        sendPlain(toEmail, "Attendance Alert — " + subject, body);
        log.info("Absence alert sent to {} for subject {} on {}", toEmail, subject, date);
    }

    /**
     * Warns a student their attendance has dropped below the threshold.
     */
    @Async
    public void sendLowAttendanceAlert(String toEmail, String studentName, double percentage) {
        String body = "Dear " + studentName + ",\n\n"
                + "Your current attendance is " + String.format("%.1f", percentage) + "%, "
                + "which is below the required 75%.\n\n"
                + "Please attend classes regularly to avoid academic consequences.\n\n"
                + "Regards,\nSmart Attendance System";

        sendPlain(toEmail, "Low Attendance Warning", body);
        log.info("Low attendance alert sent to {} ({} %)", toEmail, String.format("%.1f", percentage));
    }

    // ── Low-level send helpers (private) ───────────────────────────────────

    /**
     * Sends a plain-text email. Used for simple student alerts.
     */
    private void sendPlain(String toEmail, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(toEmail);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
        } catch (Exception e) {
            log.error("Failed to send plain email to {}: {}", toEmail, e.getMessage(), e);
        }
    }

    /**
     * Sends an HTML email via MimeMessage. Used for rich teacher summaries.
     */
    private void sendHtml(String toEmail, String subject, String html) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(msg);
        } catch (Exception e) {
            log.error("Failed to send HTML email to {}: {}", toEmail, e.getMessage(), e);
        }
    }

    // ── HTML builder ───────────────────────────────────────────────────────

    private String buildSessionHtml(Session session, List<Attendance> records,
                                    long present, long absent, long late,
                                    long ipFlag, long overridden) {

        String startStr = session.getStartTime() != null ? session.getStartTime().format(FMT) : "—";
        String endStr   = session.getEndTime()   != null ? session.getEndTime().format(FMT)   : "—";

        StringBuilder rows = new StringBuilder();
        for (Attendance a : records) {
            String statusColor = "PRESENT".equalsIgnoreCase(a.getFinalStatus()) ? "#16a34a" : "#dc2626";
            rows.append("<tr>")
                .append("<td style='padding:8px 12px;border-bottom:1px solid #e5e7eb;'>")
                    .append(esc(a.getStudentName())).append("</td>")
                .append("<td style='padding:8px 12px;border-bottom:1px solid #e5e7eb;color:")
                    .append(statusColor).append(";font-weight:600;'>").append(a.getFinalStatus()).append("</td>")
                .append("<td style='padding:8px 12px;border-bottom:1px solid #e5e7eb;'>")
                    .append(a.getTrustScore()).append("%</td>")
                .append("<td style='padding:8px 12px;border-bottom:1px solid #e5e7eb;font-size:12px;color:#6b7280;'>")
                    .append(buildFlags(a)).append("</td>")
                .append("</tr>");
        }

        return "<!DOCTYPE html><html><body style='font-family:sans-serif;color:#111827;'>"
            + "<div style='max-width:700px;margin:0 auto;'>"
            + "<h2 style='background:#1d4ed8;color:#fff;padding:16px 24px;border-radius:8px 8px 0 0;margin:0;'>📋 Session Summary</h2>"
            + "<div style='border:1px solid #e5e7eb;border-top:none;border-radius:0 0 8px 8px;padding:24px;'>"
            + "<table style='width:100%;margin-bottom:24px;'>"
            + row("Subject",   "<strong>" + esc(session.getSubject()) + "</strong>")
            + row("Batch",     esc(session.getBatch()))
            + row("Classroom", esc(session.getClassroom()))
            + row("Started",   startStr)
            + row("Ended",     endStr)
            + "</table>"
            + "<div style='display:flex;gap:12px;flex-wrap:wrap;margin-bottom:24px;'>"
            + chip("✅ Present",     present,    "#dcfce7", "#166534")
            + chip("❌ Absent",      absent,     "#fee2e2", "#991b1b")
            + chip("⏱ Late",        late,       "#fef9c3", "#854d0e")
            + chip("🌐 IP Flag",     ipFlag,     "#fce7f3", "#9d174d")
            + chip("✏️ Overridden", overridden, "#ede9fe", "#5b21b6")
            + "</div>"
            + "<table style='width:100%;border-collapse:collapse;'>"
            + "<thead><tr style='background:#f3f4f6;'>"
            + "<th style='padding:10px 12px;text-align:left;font-size:13px;color:#374151;'>Student</th>"
            + "<th style='padding:10px 12px;text-align:left;font-size:13px;color:#374151;'>Status</th>"
            + "<th style='padding:10px 12px;text-align:left;font-size:13px;color:#374151;'>Trust</th>"
            + "<th style='padding:10px 12px;text-align:left;font-size:13px;color:#374151;'>Flags</th>"
            + "</tr></thead><tbody>" + rows + "</tbody></table>"
            + "<p style='margin-top:24px;font-size:12px;color:#9ca3af;'>Sent by Smart Attendance System</p>"
            + "</div></div></body></html>";
    }

    // ── Micro-helpers ──────────────────────────────────────────────────────

    private String row(String label, String value) {
        return "<tr><td style='color:#6b7280;width:140px;'>" + label + "</td><td>" + value + "</td></tr>";
    }

    private String chip(String label, long value, String bg, String color) {
        return "<div style='background:" + bg + ";color:" + color
             + ";padding:8px 16px;border-radius:9999px;font-weight:600;font-size:14px;'>"
             + label + ": " + value + "</div>";
    }

    private String buildFlags(Attendance a) {
        StringBuilder sb = new StringBuilder();
        if (a.isLateSubmission())        sb.append("⏱ Late ");
        if (a.isIpMismatch())            sb.append("🌐 IP Mismatch ");
        if (a.getOverriddenBy() != null) sb.append("✏️ Overridden by ").append(a.getOverriddenBy()).append(" ");
        return sb.length() == 0 ? "—" : sb.toString().trim();
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}