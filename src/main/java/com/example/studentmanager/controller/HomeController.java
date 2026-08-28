package com.example.studentmanager.controller;

import com.example.studentmanager.service.StudentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final StudentService studentService;

    @Autowired
    public HomeController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("totalStudents", studentService.count());
        model.addAttribute("courseBreakdown", studentService.courseBreakdown());
        model.addAttribute("courseCount", studentService.distinctCourses().size());
        model.addAttribute("recentStudents", studentService.recentStudents(5));
        return "dashboard";
    }
}
