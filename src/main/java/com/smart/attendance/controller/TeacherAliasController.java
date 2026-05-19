package com.smart.attendance.controller;

import com.smart.attendance.model.Teacher;
import com.smart.attendance.service.TeacherService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/teacher-aliases")
public class TeacherAliasController {

    private final TeacherService teacherService;

    public TeacherAliasController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @GetMapping
    public List<Teacher> list() {
        return teacherService.findAll();
    }
}