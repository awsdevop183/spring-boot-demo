package com.example.studentmanager.service;

public class CourseStat {

    private final String course;
    private final long count;
    private final long percentage;

    public CourseStat(String course, long count, long percentage) {
        this.course = course;
        this.count = count;
        this.percentage = percentage;
    }

    public String getCourse() {
        return course;
    }

    public long getCount() {
        return count;
    }

    public long getPercentage() {
        return percentage;
    }
}
