package com.smart.attendance.ui;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SmartAttendanceUI {

    @GetMapping({"/", "/ui"})
    public String home() {
        return "index";
    }
}