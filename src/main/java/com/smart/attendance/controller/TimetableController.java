package com.smart.attendance.controller;

import com.smart.attendance.model.Session;
import com.smart.attendance.model.Timetable;
import com.smart.attendance.service.SessionService;
import com.smart.attendance.service.TimetableService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/timetable")
public class TimetableController {

    private final TimetableService timetableService;
    private final SessionService   sessionService;

    public TimetableController(TimetableService timetableService,
                               SessionService sessionService) {
        this.timetableService = timetableService;
        this.sessionService   = sessionService;
    }

    // ── GET all ──────────────────────────────────────────────────────────────
    @GetMapping
    public List<Timetable> list() {
        return timetableService.findAll();
    }

    // ── GET by teacher ───────────────────────────────────────────────────────
    @GetMapping("/teacher/{teacherId}")
    public List<Timetable> byTeacher(@PathVariable String teacherId) {
        return timetableService.findByTeacherId(teacherId);
    }

    // ── GET today's slots for teacher ────────────────────────────────────────
    @GetMapping("/teacher/{teacherId}/today")
    public List<Timetable> todayForTeacher(@PathVariable String teacherId) {
        return timetableService.getTodayForTeacher(teacherId);
    }

    // ── GET today's slots for batch (student view) ───────────────────────────
    @GetMapping("/batch/{batch}/today")
    public List<Timetable> todayForBatch(@PathVariable String batch) {
        return timetableService.getTodayForBatch(batch);
    }

    // ── GET by batch ─────────────────────────────────────────────────────────
    @GetMapping("/batch/{batch}")
    public List<Timetable> byBatch(@PathVariable String batch) {
        return timetableService.findByBatch(batch);
    }

    // ── POST single entry ────────────────────────────────────────────────────
    @PostMapping
    public Timetable create(@RequestBody Timetable body) {
        return timetableService.save(body);
    }

    // ── POST bulk entries ────────────────────────────────────────────────────
    @PostMapping("/bulk")
    public List<Timetable> bulk(@RequestBody List<Timetable> entries) {
        return timetableService.saveAll(entries);
    }

    // ── POST import CSV ──────────────────────────────────────────────────────
    @PostMapping("/upload")
    public ResponseEntity<?> uploadCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "teacherId", required = false, defaultValue = "") String teacherId) {
        try {
            List<Timetable> saved = timetableService.importFromCsv(file, teacherId);
            return ResponseEntity.ok(Map.of(
                "message", "Imported " + saved.size() + " entries",
                "count",   saved.size(),
                "entries", saved
            ));
        } catch (Exception e) {
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        }
    }

    // ── POST start session from timetable slot ───────────────────────────────
    @PostMapping("/{id}/start-session")
    public ResponseEntity<?> startSessionFromSlot(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return timetableService.findById(id).map(slot -> {
            try {
                Session session = new Session();
                session.setTeacherId(slot.getTeacherId());
                session.setSubject(slot.getSubject());
                session.setClassroom(slot.getClassroom());
                session.setBatch(slot.getBatch());

                // FIX: radiusMeters is now double (was int) to match Double.parseDouble result
                double radius = (body != null && body.containsKey("radiusMeters"))
                    ? Double.parseDouble(body.get("radiusMeters").toString())
                    : 100.0;
                session.setRadiusMeters(radius);

                session.setWifiLocked(body != null && Boolean.TRUE.equals(body.get("wifiLocked")));
                session.setWifiName(body != null && body.containsKey("wifiName")
                    ? body.get("wifiName").toString() : "");
                session.setLatitude(0.0);
                session.setLongitude(0.0);

                Session created = sessionService.createSession(session);
                return ResponseEntity.ok(Map.of(
                    "session",    created,
                    "timetable",  slot,
                    "message",    "Session started from timetable slot"
                ));
            } catch (Exception e) {
                return ResponseEntity.status(500)
                    .body(Map.of("error", e.getMessage()));
            }
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── DELETE single ────────────────────────────────────────────────────────
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        timetableService.deleteById(id);
    }

    // ── DELETE all ───────────────────────────────────────────────────────────
    @DeleteMapping("/all")
    public ResponseEntity<?> deleteAll() {
        timetableService.deleteAll();
        return ResponseEntity.ok(Map.of("message", "All timetable entries deleted"));
    }
}