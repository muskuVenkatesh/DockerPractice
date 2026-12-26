package com.example.lms;

import com.example.lms.model.Course;
import com.example.lms.model.Lesson;
import com.example.lms.repository.InMemoryLmsRepository;
import com.example.lms.service.CourseService;
import com.example.lms.service.ProgressService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LmsServiceTest {

    private CourseService courseService;
    private ProgressService progressService;

    @BeforeEach
    void setUp() {
        InMemoryLmsRepository repository = new InMemoryLmsRepository();
        courseService = new CourseService(repository);
        progressService = new ProgressService(repository);
    }

    @Test
    void seedsInitialCoursesAndModules() {
        assertTrue(courseService.listCourses().size() >= 3);
        assertTrue(courseService.listModules().size() >= 6);
    }

    @Test
    void managesCourseAndLessonLifecycle() {
        Course created = courseService.createCourse(
                "Kubernetes Basics",
                "Learn pods, deployments, and services.",
                "Orchestration",
                "Intermediate",
                "Test Instructor"
        );
        assertNotNull(courseService.getCourse(created.getId()));

        Lesson lesson = courseService.addLesson(created.getId(), "Pods 101", "A pod wraps containers.", 10);
        assertNotNull(lesson);
        assertEquals(1, courseService.getCourse(created.getId()).getLessons().size());

        assertTrue(courseService.updateCourse(
                created.getId(), "Kubernetes 101", "Updated description", "Orchestration", "Beginner", "Test Instructor"
        ));
        assertEquals("Kubernetes 101", courseService.getCourse(created.getId()).getTitle());

        assertTrue(courseService.deleteLesson(created.getId(), lesson.getId()));
        assertEquals(0, courseService.getCourse(created.getId()).getLessons().size());

        assertTrue(courseService.deleteCourse(created.getId()));
    }

    @Test
    void rejectsBlankCourseTitle() {
        assertThrows(IllegalArgumentException.class, () ->
                courseService.createCourse("   ", "desc", "cat", "Beginner", "inst"));
    }

    @Test
    void tracksProgressPerStudentIndependently() {
        Course course = courseService.createCourse("Git Basics", "Version control.", "DevOps", "Beginner", "Coach");
        Lesson l1 = courseService.addLesson(course.getId(), "Commits", "Save snapshots.", 8);
        Lesson l2 = courseService.addLesson(course.getId(), "Branches", "Work in parallel.", 12);

        assertEquals(0, progressService.getCourseProgressPercent("stu-1", course));

        progressService.setCompleted("stu-1", l1.getId(), true);
        assertEquals(50, progressService.getCourseProgressPercent("stu-1", course));
        assertEquals(0, progressService.getCourseProgressPercent("stu-2", course));

        progressService.setCompleted("stu-1", l2.getId(), true);
        assertEquals(100, progressService.getCourseProgressPercent("stu-1", course));

        progressService.setCompleted("stu-1", l1.getId(), false);
        assertEquals(50, progressService.getCourseProgressPercent("stu-1", course));
    }
}
