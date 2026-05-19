package com.smart.attendance.repository;

import com.smart.attendance.model.Timetable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {
    List<Timetable> findByTeacherId(String teacherId);
    List<Timetable> findByBatch(String batch);
    List<Timetable> findByBatchAndDayOfWeek(String batch, String dayOfWeek);
    List<Timetable> findByTeacherIdAndDayOfWeek(String teacherId, String dayOfWeek);
    List<Timetable> findByTeacherIdAndActive(String teacherId, boolean active);
}