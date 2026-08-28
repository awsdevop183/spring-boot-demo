package com.example.studentmanager.service;

import com.example.studentmanager.entity.Student;
import com.example.studentmanager.repository.StudentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private final StudentRepository studentRepository;

    @Autowired
    public StudentService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public List<Student> findAll() {
        return studentRepository.findAll();
    }

    public Student findById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Student not found with id " + id));
    }

    public Student save(Student student) {
        return studentRepository.save(student);
    }

    public void deleteById(Long id) {
        if (studentRepository.existsById(id)) {
            studentRepository.deleteById(id);
        }
    }

    public List<Student> search(String keyword, String course) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;
        String normalizedCourse = StringUtils.hasText(course) ? course.trim() : null;

        return studentRepository.findAll().stream()
                .filter(s -> normalizedKeyword == null
                        || s.getName().toLowerCase().contains(normalizedKeyword)
                        || s.getEmail().toLowerCase().contains(normalizedKeyword))
                .filter(s -> normalizedCourse == null || normalizedCourse.equals(s.getCourse()))
                .sorted(Comparator.comparing(Student::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    public List<String> distinctCourses() {
        return studentRepository.findAll().stream()
                .map(Student::getCourse)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }

    public long count() {
        return studentRepository.count();
    }

    public List<CourseStat> courseBreakdown() {
        List<Student> all = studentRepository.findAll();
        long total = all.size();

        Map<String, Long> counts = all.stream()
                .collect(Collectors.groupingBy(Student::getCourse, Collectors.counting()));

        return counts.entrySet().stream()
                .map(e -> new CourseStat(e.getKey(), e.getValue(), total == 0 ? 0 : Math.round(e.getValue() * 100.0 / total)))
                .sorted(Comparator.comparing(CourseStat::getCount).reversed())
                .collect(Collectors.toList());
    }

    public List<Student> recentStudents(int limit) {
        return studentRepository.findAll().stream()
                .sorted(Comparator.comparing(Student::getId).reversed())
                .limit(limit)
                .collect(Collectors.toList());
    }
}
