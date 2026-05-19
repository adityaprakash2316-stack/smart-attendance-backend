package com.smart.attendance.controller;

import com.smart.attendance.model.CorrectionRequest;
import com.smart.attendance.service.CorrectionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/corrections")
public class CorrectionController {

    private final CorrectionService correctionService;

    public CorrectionController(CorrectionService correctionService) {
        this.correctionService = correctionService;
    }

    @PostMapping
    public ResponseEntity<?> submit(@RequestBody CorrectionRequest request) {
        return ResponseEntity.ok(correctionService.submit(request));
    }

    @GetMapping
    public List<CorrectionRequest> getAll() {
        return correctionService.getAll();
    }

    @GetMapping("/pending")
    public List<CorrectionRequest> getPending() {
        return correctionService.getPending();
    }

    @GetMapping("/student/{studentId}")
    public List<CorrectionRequest> getByStudent(@PathVariable Long studentId) {
        return correctionService.getByStudent(studentId);
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable Long id, @RequestBody Map<String, String> body) {
        try {
            String resolvedBy = body.getOrDefault("resolvedBy", "Teacher");
            return ResponseEntity.ok(correctionService.resolve(id, "APPROVED", resolvedBy));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable Long id, @RequestBody Map<String, String> body) {
        try {
            String resolvedBy = body.getOrDefault("resolvedBy", "Teacher");
            return ResponseEntity.ok(correctionService.resolve(id, "REJECTED", resolvedBy));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        correctionService.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }
}