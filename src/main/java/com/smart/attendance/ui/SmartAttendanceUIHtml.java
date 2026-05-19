package com.smart.attendance.ui;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SmartAttendanceUIHtml {

    @GetMapping("/ui/html")
    public String htmlShell() {
        return "index";
    }
}