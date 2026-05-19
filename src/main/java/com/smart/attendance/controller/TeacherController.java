package com.smart.attendance.controller;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.service.TeacherService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/teachers")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Teacher teacher) {
        try {
            Teacher saved = teacherService.register(teacher);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            Map<String, Object> response = teacherService.login(
                body.get("email"), body.get("password"));
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public List<Teacher> getAll() {
        List<Teacher> teachers = teacherService.findAll();
        teachers.forEach(t -> t.setPassword(null));
        return teachers;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return teacherService.findById(id)
            .map(t -> { t.setPassword(null); return ResponseEntity.ok(t); })
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/exists")
    public ResponseEntity<?> existsByCode(@RequestParam String code) {
        return ResponseEntity.ok(Map.of("exists", teacherService.existsByCode(code)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Teacher updated) {
        return teacherService.findById(id).map(existing -> {
            if (updated.getName()       != null) existing.setName(updated.getName());
            if (updated.getDepartment() != null) existing.setDepartment(updated.getDepartment());
            Teacher saved = teacherService.save(existing);
            saved.setPassword(null);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }
}