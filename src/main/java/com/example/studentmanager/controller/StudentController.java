package com.example.studentmanager.controller;

import com.example.studentmanager.entity.Student;
import com.example.studentmanager.service.StudentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.time.LocalDate;

@Controller
@RequestMapping("/students")
public class StudentController {

    private final StudentService studentService;

    @Autowired
    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) String course,
                        Model model) {
        model.addAttribute("students", studentService.search(keyword, course));
        model.addAttribute("keyword", keyword);
        model.addAttribute("selectedCourse", course);
        model.addAttribute("courses", studentService.distinctCourses());
        return "students/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        Student student = new Student();
        student.setEnrollmentDate(LocalDate.now());
        model.addAttribute("student", student);
        return "students/form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("student", studentService.findById(id));
        return "students/form";
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("student") Student student, BindingResult result,
                        RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return "students/form";
        }
        boolean isNew = student.getId() == null;
        studentService.save(student);
        redirectAttributes.addFlashAttribute("successMessage",
                isNew ? "Student added successfully." : "Student updated successfully.");
        return "redirect:/students";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        studentService.deleteById(id);
        redirectAttributes.addFlashAttribute("successMessage", "Student deleted.");
        return "redirect:/students";
    }
}
