package com.smart.attendance.service;

import com.smart.attendance.model.Holiday;
import com.smart.attendance.repository.HolidayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class HolidayService {

    private final HolidayRepository holidayRepository;

    public HolidayService(HolidayRepository holidayRepository) {
        this.holidayRepository = holidayRepository;
    }

    @Transactional
    public Holiday add(Holiday holiday) {
        if (holidayRepository.existsByDate(holiday.getDate())) {
            throw new IllegalArgumentException("Holiday already exists for date: " + holiday.getDate());
        }
        return holidayRepository.save(holiday);
    }

    public List<Holiday> getAll() {
        return holidayRepository.findAllByOrderByDateAsc();
    }

    public boolean isHoliday(LocalDate date) {
        if (date == null) {
            return false;
        }
        return holidayRepository.existsByDate(date);
    }

    public Optional<Holiday> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return holidayRepository.findById(id);
    }

    @Transactional
    public void deleteById(Long id) {
        if (id != null) {
            holidayRepository.deleteById(id);
        }
    }
}