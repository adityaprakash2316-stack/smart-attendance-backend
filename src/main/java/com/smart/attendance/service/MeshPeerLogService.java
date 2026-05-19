package com.smart.attendance.service;

import com.smart.attendance.repository.MeshPeerLogRepository;
import com.smart.attendance.model.MeshPeerLog;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class MeshPeerLogService {

    private final MeshPeerLogRepository repository;

    public MeshPeerLogService(MeshPeerLogRepository repository) {
        this.repository = repository;
    }

    public List<MeshPeerLog> findAll() {
        return repository.findAll();
    }

    public Optional<MeshPeerLog> findById(Long id) {
        return repository.findById(id);
    }

    public MeshPeerLog save(MeshPeerLog entity) {
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}