package com.smart.attendance.controller;

import com.smart.attendance.model.Student;
import com.smart.attendance.model.Teacher;
import com.smart.attendance.service.StudentService;
import com.smart.attendance.service.TeacherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * POST /admin/import/students  — bulk-create students from a parsed JSON array
 * POST /admin/import/teachers  — bulk-create teachers from a parsed JSON array
 * POST /admin/import/parse     — extract rows from PDF / DOCX (returns JSON rows
 *                                that the frontend then previews before importing)
 *
 * Default password rules:
 *   Student  → studentCode (roll number)
 *   Teacher  → teacherCode
 *
 * Duplicate detection: if a student/teacher with the same email already exists,
 * the row is marked "skipped" rather than throwing an error, so the rest of the
 * batch still imports cleanly.
 */
@RestController
@RequestMapping("/admin/import")
public class BulkImportController {

    private static final Logger log = LoggerFactory.getLogger(BulkImportController.class);

    private final StudentService studentService;
    private final TeacherService teacherService;

    public BulkImportController(StudentService studentService,
                                TeacherService teacherService) {
        this.studentService = studentService;
        this.teacherService = teacherService;
    }

    // ── DTOs ──────────────────────────────────────────────────────────────────

    /** Mirrors the ParsedStudent interface in AdminImportPanel.tsx */
    public static class StudentImportRow {
        public String name;
        public String email;
        public String batch;
        public String studentCode;   // roll number → default password
        public String semester;
        public String department;
    }

    /** Mirrors the ParsedTeacher interface in AdminImportPanel.tsx */
    public static class TeacherImportRow {
        public String name;
        public String email;
        public String teacherCode;   // → default password
        public String department;
        public String subject;
    }

    /** Per-row outcome sent back to the frontend */
    public static class RowResult {
        public String name;
        public String email;
        public String status;   // "created" | "skipped" | "failed"
        public String reason;

        public RowResult(String name, String email, String status, String reason) {
            this.name   = name;
            this.email  = email;
            this.status = status;
            this.reason = reason;
        }
    }

    /** Aggregate response */
    public static class ImportResult {
        public int             created;
        public int             skipped;
        public int             failed;
        public List<RowResult> details = new ArrayList<>();
    }

    // ── Bulk student import ───────────────────────────────────────────────────

    @PostMapping("/students")
    public ResponseEntity<ImportResult> importStudents(
            @RequestBody List<StudentImportRow> rows) {

        ImportResult result = new ImportResult();

        for (StudentImportRow row : rows) {
            if (row.name == null || row.email == null || row.email.isBlank()) {
                result.failed++;
                result.details.add(new RowResult(row.name, row.email,
                        "failed", "Missing name or email"));
                continue;
            }

            try {
                // Skip if email already registered
                if (studentService.existsByEmail(row.email.trim())) {
                    result.skipped++;
                    result.details.add(new RowResult(row.name, row.email,
                            "skipped", "Email already registered"));
                    continue;
                }

                Student s = new Student();
                s.setName(row.name.trim());
                s.setEmail(row.email.trim().toLowerCase());
                s.setBatch(row.batch != null ? row.batch.trim().toUpperCase() : "UNKNOWN");
                s.setStudentCode(row.studentCode != null
                        ? row.studentCode.trim()
                        : row.email.split("@")[0]);

                // Default password = roll number; StudentService.register() hashes it
                s.setPassword(s.getStudentCode());

                if (row.semester   != null) s.setSemester(row.semester.trim());
                if (row.department != null) s.setDepartment(row.department.trim());

                studentService.register(s);
                result.created++;
                result.details.add(new RowResult(row.name, row.email, "created", null));
                log.info("Bulk import created student: {} ({})", row.name, row.email);

            } catch (Exception e) {
                result.failed++;
                result.details.add(new RowResult(row.name, row.email,
                        "failed", e.getMessage()));
                log.warn("Bulk import failed for student {}: {}", row.email, e.getMessage());
            }
        }

        log.info("Student bulk import complete — created={} skipped={} failed={}",
                result.created, result.skipped, result.failed);
        return ResponseEntity.ok(result);
    }

    // ── Bulk teacher import ───────────────────────────────────────────────────

    @PostMapping("/teachers")
    public ResponseEntity<ImportResult> importTeachers(
            @RequestBody List<TeacherImportRow> rows) {

        ImportResult result = new ImportResult();

        for (TeacherImportRow row : rows) {
            if (row.name == null || row.email == null || row.email.isBlank()) {
                result.failed++;
                result.details.add(new RowResult(row.name, row.email,
                        "failed", "Missing name or email"));
                continue;
            }

            try {
                if (teacherService.existsByEmail(row.email.trim())) {
                    result.skipped++;
                    result.details.add(new RowResult(row.name, row.email,
                            "skipped", "Email already registered"));
                    continue;
                }

                Teacher t = new Teacher();
                t.setName(row.name.trim());
                t.setEmail(row.email.trim().toLowerCase());
                t.setTeacherCode(row.teacherCode != null
                        ? row.teacherCode.trim().toUpperCase()
                        : "T" + row.email.split("@")[0].toUpperCase());

                // Default password = teacher code
                t.setPassword(t.getTeacherCode());

                if (row.department != null) t.setDepartment(row.department.trim());

                teacherService.register(t);
                result.created++;
                result.details.add(new RowResult(row.name, row.email, "created", null));
                log.info("Bulk import created teacher: {} ({})", row.name, row.email);

            } catch (Exception e) {
                result.failed++;
                result.details.add(new RowResult(row.name, row.email,
                        "failed", e.getMessage()));
                log.warn("Bulk import failed for teacher {}: {}", row.email, e.getMessage());
            }
        }

        log.info("Teacher bulk import complete — created={} skipped={} failed={}",
                result.created, result.skipped, result.failed);
        return ResponseEntity.ok(result);
    }

    // ── PDF / DOCX parse ─────────────────────────────────────────────────────
    //
    // Extracts raw text from uploaded PDF or DOCX, then attempts to locate
    // rows by splitting on newlines and finding email addresses.
    //
    // For PDF: uses Apache PDFBox (add to pom.xml if not present):
    //   <dependency>
    //     <groupId>org.apache.pdfbox</groupId>
    //     <artifactId>pdfbox</artifactId>
    //     <version>3.0.1</version>
    //   </dependency>
    //
    // For DOCX: uses Apache POI (already in pom.xml for Excel export):
    //   org.apache.poi:poi-ooxml is already a dependency.
    //
    // If neither library is available for a given file type, returns an
    // informative error so the user knows to use CSV instead.
    // ─────────────────────────────────────────────────────────────────────────

    @PostMapping(value = "/parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> parseFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "mode", defaultValue = "student") String mode) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No file uploaded"));
        }

        String filename = Objects.requireNonNull(file.getOriginalFilename(), "").toLowerCase();
        String text;

        try {
            if (filename.endsWith(".pdf")) {
                text = extractPdfText(file);
            } else if (filename.endsWith(".docx")) {
                text = extractDocxText(file);
            } else if (filename.endsWith(".doc")) {
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Old .doc format is not supported. Please save as .docx or export to CSV."));
            } else {
                return ResponseEntity.badRequest().body(Map.of(
                        "error", "Unsupported file type for server-side parsing. Use CSV for best results."));
            }
        } catch (UnsupportedOperationException e) {
            return ResponseEntity.status(501).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("File parse error", e);
            return ResponseEntity.status(500).body(Map.of("error", "Could not read file: " + e.getMessage()));
        }

        // ── Heuristic row extraction ──────────────────────────────────────────
        // Split text into lines, find lines that contain an email address, then
        // attempt to pull name / batch / code from surrounding context.
        List<Map<String, String>> rows = extractRowsFromText(text, mode);

        if (rows.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Could not extract any rows from the file. "
                           + "Make sure each student/teacher entry contains an email address. "
                           + "For best results use CSV format."));
        }

        log.info("Parsed {} rows from {} (mode={})", rows.size(), filename, mode);
        return ResponseEntity.ok(Map.of("rows", rows, "count", rows.size()));
    }

    // ── Text extraction helpers ───────────────────────────────────────────────

    private String extractPdfText(MultipartFile file) throws Exception {
        try {
            Class<?> pdfDoc  = Class.forName("org.apache.pdfbox.pdmodel.PDDocument");
            Class<?> stripper = Class.forName("org.apache.pdfbox.text.PDFTextStripper");
            Object doc = pdfDoc.getMethod("load", java.io.InputStream.class)
                               .invoke(null, file.getInputStream());
            Object strip = stripper.getDeclaredConstructor().newInstance();
            String text  = (String) stripper.getMethod("getText", pdfDoc).invoke(strip, doc);
            pdfDoc.getMethod("close").invoke(doc);
            return text;
        } catch (ClassNotFoundException e) {
            throw new UnsupportedOperationException(
                "PDF parsing requires Apache PDFBox. "
                + "Add 'pdfbox:3.0.1' to pom.xml or use CSV format instead.");
        }
    }

    private String extractDocxText(MultipartFile file) throws Exception {
        try {
            Class<?> xwpf = Class.forName("org.apache.poi.xwpf.usermodel.XWPFDocument");
            Class<?> extractor = Class.forName("org.apache.poi.xwpf.extractor.XWPFWordExtractor");
            Object doc  = xwpf.getConstructor(java.io.InputStream.class)
                              .newInstance(file.getInputStream());
            Object ext  = extractor.getConstructor(xwpf).newInstance(doc);
            String text = (String) extractor.getMethod("getText").invoke(ext);
            extractor.getMethod("close").invoke(ext);
            return text;
        } catch (ClassNotFoundException e) {
            throw new UnsupportedOperationException(
                "DOCX parsing requires Apache POI (poi-ooxml). "
                + "It should already be in pom.xml from the Excel export feature. "
                + "If missing, add 'poi-ooxml:5.2.5' or use CSV format instead.");
        }
    }

    private List<Map<String, String>> extractRowsFromText(String text, String mode) {
        List<Map<String, String>> rows = new ArrayList<>();
        if (text == null || text.isBlank()) return rows;

        String[] lines = text.split("[\\r\\n]+");
        String emailRegex = "[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}";

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (!line.matches(".*" + emailRegex + ".*")) continue;

            // Extract email
            String email = Arrays.stream(line.split("\\s+|,|;|\\|"))
                .filter(t -> t.matches(emailRegex))
                .findFirst().orElse(null);
            if (email == null) continue;

            // Try to find name: look for a non-email token that looks like a name
            String name = Arrays.stream(line.split("\\s+|,|;|\\|"))
                .filter(t -> !t.matches(emailRegex) && t.length() > 1
                          && !t.matches("\\d+") && !t.equalsIgnoreCase("na"))
                .findFirst()
                .orElse(i > 0 ? lines[i - 1].trim() : "");

            // Other tokens
            String[] tokens = line.split("\\s+|,|;|\\|");

            Map<String, String> row = new LinkedHashMap<>();
            row.put("name",  name.trim());
            row.put("email", email.trim().toLowerCase());

            if ("student".equals(mode)) {
                // Look for a roll number pattern (alphanumeric, 4-12 chars)
                String code = Arrays.stream(tokens)
                    .filter(t -> t.matches("[A-Za-z0-9]{4,12}") && !t.contains("@") && !t.equalsIgnoreCase(name))
                    .findFirst().orElse(email.split("@")[0]);
                // Batch: short uppercase token like 6A3, CS-A, etc.
                String batch = Arrays.stream(tokens)
                    .filter(t -> t.matches("[0-9][A-Za-z0-9]{1,4}") || t.matches("[A-Z]{2,5}-?[A-Z0-9]{1,3}"))
                    .findFirst().orElse("Unknown");
                row.put("studentCode", code);
                row.put("batch",       batch);
                row.put("semester",    "");
                row.put("department",  "");
            } else {
                String code = Arrays.stream(tokens)
                    .filter(t -> t.matches("[A-Za-z0-9]{3,10}") && !t.contains("@"))
                    .findFirst().orElse("T" + email.split("@")[0].toUpperCase());
                row.put("teacherCode", code);
                row.put("department",  "");
                row.put("subject",     "");
            }

            rows.add(row);
        }

        return rows;
    }
}