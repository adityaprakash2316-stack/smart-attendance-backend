package com.smart.attendance.service;

import com.smart.attendance.model.Message;
import com.smart.attendance.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class MessageService {

    private final MessageRepository messageRepository;

    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    public Message send(Message message) {
        message.setTimestamp(LocalDateTime.now());
        message.setRead(false);
        return messageRepository.save(message);
    }

    public List<Message> getMessagesForStudent(Long studentId) {
        return messageRepository.findByStudentId(studentId);
    }

    public List<Message> getAllBroadcasts() {
        return messageRepository.findByBroadcastTrueOrderByTimestampDesc();
    }

    public List<Message> getAll() {
        return messageRepository.findAll();
    }

    public Optional<Message> findById(Long id) {
        return messageRepository.findById(id);
    }

    public Message markRead(Long id) {
        Message message = messageRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Message not found: " + id));
        message.setRead(true);
        return messageRepository.save(message);
    }

    public void deleteById(Long id) {
        messageRepository.deleteById(id);
    }
}