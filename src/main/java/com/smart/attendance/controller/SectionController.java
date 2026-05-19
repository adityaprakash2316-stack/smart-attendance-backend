package com.smart.attendance.controller;

import com.smart.attendance.model.Section;
import com.smart.attendance.service.SectionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sections")
public class SectionController {

    private final SectionService sectionService;

    public SectionController(SectionService sectionService) {
        this.sectionService = sectionService;
    }

    @GetMapping
    public List<Section> list() {
        return sectionService.findAll();
    }

    @GetMapping("/{id}")
    public Section get(@PathVariable Long id) {
        return sectionService.findById(id).orElseThrow();
    }

    @PostMapping
    public Section create(@RequestBody Section body) {
        return sectionService.save(body);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        sectionService.deleteById(id);
    }
}
