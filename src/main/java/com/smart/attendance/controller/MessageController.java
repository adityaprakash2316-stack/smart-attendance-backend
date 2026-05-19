package com.smart.attendance.controller;

import com.smart.attendance.model.Message;
import com.smart.attendance.service.MessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping
    public ResponseEntity<?> send(@RequestBody Message message) {
        return ResponseEntity.ok(messageService.send(message));
    }

    @GetMapping
    public List<Message> getAll() {
        return messageService.getAll();
    }

    @GetMapping("/student/{studentId}")
    public List<Message> getForStudent(@PathVariable Long studentId) {
        return messageService.getMessagesForStudent(studentId);
    }

    @GetMapping("/broadcasts")
    public List<Message> getBroadcasts() {
        return messageService.getAllBroadcasts();
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(messageService.markRead(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        messageService.deleteById(id);
        return ResponseEntity.ok(Map.of("deleted", true));
    }
}