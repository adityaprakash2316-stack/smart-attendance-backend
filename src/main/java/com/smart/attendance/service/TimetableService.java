package com.smart.attendance.service;

import com.smart.attendance.repository.TimetableRepository;
import com.smart.attendance.model.Timetable;
import org.springframework.stereotype.Service;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class TimetableService {

    private final TimetableRepository repository;

    public TimetableService(TimetableRepository repository) {
        this.repository = repository;
    }

    public List<Timetable> findAll() {
        return repository.findAll();
    }

    public List<Timetable> findByTeacherId(String teacherId) {
        return repository.findByTeacherId(teacherId);
    }

    public List<Timetable> findByBatch(String batch) {
        return repository.findByBatch(batch);
    }

    public Optional<Timetable> findById(Long id) {
        return repository.findById(id);
    }

    public Timetable save(Timetable entity) {
        return repository.save(entity);
    }

    public List<Timetable> saveAll(List<Timetable> entries) {
        return repository.saveAll(entries);
    }

    public void deleteById(Long id) {
        repository.deleteById(id);
    }

    public void deleteAll() {
        repository.deleteAll();
    }

    // ── Get today's timetable for a teacher ──────────────────────────────────
    public List<Timetable> getTodayForTeacher(String teacherId) {
        String today = LocalDate.now().getDayOfWeek()
            .name().substring(0, 3).toUpperCase(); // MON, TUE...
        return repository.findByTeacherIdAndDayOfWeek(teacherId, today);
    }

    // ── Get today's timetable for a batch ───────────────────────────────────
    public List<Timetable> getTodayForBatch(String batch) {
        String today = LocalDate.now().getDayOfWeek()
            .name().substring(0, 3).toUpperCase();
        return repository.findByBatchAndDayOfWeek(batch, today);
    }

    // ── Import from CSV ──────────────────────────────────────────────────────
    // Expected CSV headers:
    // teacherId,subject,classroom,batch,semester,dayOfWeek,startTime,endTime
    public List<Timetable> importFromCsv(MultipartFile file, String defaultTeacherId) throws Exception {
        List<Timetable> entries = new ArrayList<>();

        // FIX: replaced deprecated withFirstRecordAsHeader().withIgnoreHeaderCase().withTrim()
        //      with the current builder API equivalent
        CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser csv = new CSVParser(reader, csvFormat)) {

            for (CSVRecord record : csv) {
                Timetable t = new Timetable();
                t.setTeacherId(getOrDefault(record, "teacherId", defaultTeacherId));
                t.setSubject(record.get("subject"));
                t.setClassroom(record.get("classroom"));
                t.setBatch(record.get("batch").toUpperCase().trim());
                t.setSemester(getOrDefault(record, "semester", ""));
                t.setDayOfWeek(record.get("dayOfWeek").toUpperCase().trim());
                t.setStartTime(record.get("startTime").trim());
                t.setEndTime(record.get("endTime").trim());
                entries.add(t);
            }
        }

        return repository.saveAll(entries);
    }

    private String getOrDefault(CSVRecord record, String key, String defaultVal) {
        try { return record.get(key); } catch (Exception e) { return defaultVal; }
    }
}