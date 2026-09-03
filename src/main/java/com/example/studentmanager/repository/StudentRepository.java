package com.example.studentmanager.repository;

import com.example.studentmanager.entity.Student;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Plain in-memory storage - this is a demo app with no database. Data
 * resets whenever the app restarts; seeded with a few sample students so
 * the UI isn't empty on first load.
 */
@Repository
public class StudentRepository {

    private final Map<Long, Student> students = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public StudentRepository() {
        seed("Ada Lovelace", "ada@example.com", "Computer Science", LocalDate.of(2026, 1, 15));
        seed("Grace Hopper", "grace@example.com", "Computer Science", LocalDate.of(2026, 2, 1));
        seed("Alan Turing", "alan@example.com", "Mathematics", LocalDate.of(2026, 1, 20));
    }

    private void seed(String name, String email, String course, LocalDate enrollmentDate) {
        save(new Student(name, email, course, enrollmentDate));
    }

    public List<Student> findAll() {
        return new ArrayList<>(students.values());
    }

    public Optional<Student> findById(Long id) {
        return Optional.ofNullable(students.get(id));
    }

    public boolean existsById(Long id) {
        return students.containsKey(id);
    }

    public Student save(Student student) {
        if (student.getId() == null) {
            student.setId(nextId.getAndIncrement());
        }
        students.put(student.getId(), student);
        return student;
    }

    public void deleteById(Long id) {
        students.remove(id);
    }

    public long count() {
        return students.size();
    }
}
