package com.smart.attendance.service;

import com.smart.attendance.model.CorrectionRequest;
import com.smart.attendance.repository.CorrectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class CorrectionService {

    private final CorrectionRepository correctionRepository;

    public CorrectionService(CorrectionRepository correctionRepository) {
        this.correctionRepository = correctionRepository;
    }

    @Transactional
    public CorrectionRequest submit(CorrectionRequest request) {
        request.setStatus("PENDING");
        request.setCreatedAt(LocalDateTime.now());
        return correctionRepository.save(request);
    }

    public List<CorrectionRequest> getAll() {
        return correctionRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<CorrectionRequest> getByStudent(Long studentId) {
        if (studentId == null) {
            return List.of();
        }
        return correctionRepository.findByStudentId(studentId);
    }

    public List<CorrectionRequest> getPending() {
        return correctionRepository.findByStatus("PENDING");
    }

    public Optional<CorrectionRequest> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return correctionRepository.findById(id);
    }

    @Transactional
    public CorrectionRequest resolve(Long id, String status, String resolvedBy) {
        if (id == null) {
            throw new IllegalArgumentException("Request ID cannot be null");
        }

        CorrectionRequest req = correctionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Request not found: " + id));

        req.setStatus(status);
        req.setResolvedAt(LocalDateTime.now());
        req.setResolvedBy(resolvedBy);

        return correctionRepository.save(req);
    }

    @Transactional
    public void deleteById(Long id) {
        if (id != null) {
            correctionRepository.deleteById(id);
        }
    }
}