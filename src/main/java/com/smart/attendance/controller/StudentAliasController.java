package com.smart.attendance.controller;

import com.smart.attendance.model.Student;
import com.smart.attendance.service.StudentService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/student-aliases")
public class StudentAliasController {

    private final StudentService studentService;

    public StudentAliasController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<Student> listAliases() {
        return studentService.findAll().stream()
                .filter(s -> s.getStudentCode() != null && !s.getStudentCode().isBlank())
                .collect(Collectors.toList());
    }
}