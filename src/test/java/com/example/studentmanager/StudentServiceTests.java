package com.example.studentmanager;

import com.example.studentmanager.entity.Student;
import com.example.studentmanager.service.StudentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class StudentServiceTests {

    @Autowired
    private StudentService studentService;

    @Test
    void contextLoads() {
        assertThat(studentService).isNotNull();
    }

    @Test
    void savesAndListsAStudent() {
        Student student = new Student("Ada Lovelace", "ada@example.com", "Computer Science", LocalDate.now());

        studentService.save(student);
        List<Student> students = studentService.findAll();

        assertThat(students).extracting(Student::getEmail).contains("ada@example.com");
    }
}
