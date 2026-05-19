package com.smart.attendance.service;

import com.smart.attendance.repository.NetworkLogRepository;
import com.smart.attendance.model.NetworkLog;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class NetworkLogService {

    private final NetworkLogRepository repository;

    public NetworkLogService(NetworkLogRepository repository) {
        this.repository = repository;
    }

    public List<NetworkLog> findAll() {
        return repository.findAll();
    }

    public Optional<NetworkLog> findById(Long id) {
        return repository.findById(id);
    }

    public NetworkLog save(NetworkLog entity) {
        return repository.save(entity);
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}