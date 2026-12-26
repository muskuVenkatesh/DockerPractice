package com.example.lms.repository;

import com.example.lms.model.Course;
import com.example.lms.model.Lesson;
import com.example.lms.module.LmsModule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory data store for the LMS (no database required).
 * Later, you can replace this class with a JDBC/PostgreSQL implementation
 * without changing the servlets or JSP views.
 */
public class InMemoryLmsRepository {
    private final AtomicInteger courseIdSeq = new AtomicInteger(1);
    private final AtomicInteger lessonIdSeq = new AtomicInteger(1);

    private final Map<Integer, Course> courses = new ConcurrentHashMap<>();
    private final Map<String, Set<Integer>> completedLessonsByStudent = new ConcurrentHashMap<>();
    private final Map<String, String> students = new LinkedHashMap<>();
    private final List<LmsModule> modules = new ArrayList<>();

    public InMemoryLmsRepository() {
        seedStudents();
        seedModules();
        seedCoursesAndProgress();
    }

    private void seedStudents() {
        students.put("stu-1", "Venkatesh");
        students.put("stu-2", "Ananya");
    }

    private void seedModules() {
        modules.add(new LmsModule("catalog", "Course Catalog", "com.example.lms.service.CourseService",
                "Browse, create, update, and remove courses and lessons.", "Active"));
        modules.add(new LmsModule("progress", "Progress Tracker", "com.example.lms.service.ProgressService",
                "Track lesson completion per student with percentage bars.", "Active"));
        modules.add(new LmsModule("admin", "Admin Console", "com.example.lms.web.AdminDashboardServlet",
                "Manage courses, modules, and learning content.", "Active"));
        modules.add(new LmsModule("quizzes", "Quizzes & Assessments", "com.example.lms.module.quiz (future)",
                "Add multiple-choice checks and automated scoring.", "Planned"));
        modules.add(new LmsModule("assignments", "Assignments & Submissions", "com.example.lms.module.assignment (future)",
                "Allow students to submit tasks and receive feedback.", "Planned"));
        modules.add(new LmsModule("certificates", "Certificates", "com.example.lms.module.certificate (future)",
                "Generate completion certificates once a course reaches 100%.", "Planned"));
    }

    private void seedCoursesAndProgress() {
        Course mavenCourse = createCourse(
                "Maven & Apache Tomcat Essentials",
                "Understand how Maven compiles Java code, runs unit tests, builds a WAR file, and deploys to Apache Tomcat.",
                "Java & Build Tools",
                "Beginner",
                "Rahul Sharma"
        );
        Lesson m1 = addLesson(mavenCourse.getId(), "Project Structure & pom.xml",
                "Every Maven project follows a standard layout: src/main/java for source code, src/main/webapp for JSP/HTML/web.xml, and src/test/java for unit tests. pom.xml defines dependencies, plugins, and packaging (war).",
                10);
        Lesson m2 = addLesson(mavenCourse.getId(), "Compiling, Testing & Packaging a WAR",
                "Running 'mvn clean package' cleans old builds, compiles Java classes to target/classes, runs JUnit tests via Surefire, and bundles everything into target/lms-webapp.war. Dependencies marked 'provided' are supplied by Tomcat at runtime.",
                15);
        addLesson(mavenCourse.getId(), "Deploying to Apache Tomcat",
                "Copy the WAR file into Tomcat's webapps/ folder. Tomcat automatically unpacks it and serves the app at http://localhost:8081/lms-webapp/ (or port 8080 if free). Remember to check server.xml when changing ports.",
                12);

        Course dockerCourse = createCourse(
                "Docker & Container Fundamentals",
                "Package your Java WAR application with Tomcat into a portable container image and run it consistently anywhere.",
                "Containers",
                "Beginner",
                "Priya Nair"
        );
        Lesson d1 = addLesson(dockerCourse.getId(), "Images vs. Containers",
                "A Docker image is a read-only blueprint containing your OS libraries, runtime (JDK + Tomcat), and app artifact (WAR). A container is a live, isolated running instance created from that image.",
                12);
        addLesson(dockerCourse.getId(), "Writing a Tomcat Dockerfile",
                "Start FROM tomcat:10.1-jdk17, clear default webapps if desired, COPY target/lms-webapp.war into /usr/local/tomcat/webapps/ROOT.war, EXPOSE 8080, and let Tomcat's default CMD start the server.",
                18);
        addLesson(dockerCourse.getId(), "Tagging & Running Containers",
                "Build with 'docker build -t lms-webapp:1.0 .' and run with 'docker run -p 8080:8080 lms-webapp:1.0'. Port mapping connects your host machine's port to the container's exposed port.",
                15);
        addLesson(dockerCourse.getId(), "Multi-stage Builds for Smaller Images",
                "Use a Maven build stage to compile and package your WAR, then copy only the final WAR into a clean Tomcat runtime image so build tools and source files stay out of production images.",
                20);

        Course awsCourse = createCourse(
                "AWS ECR, ECS & GitHub Actions CI/CD",
                "Push Docker images to Amazon ECR, deploy containers on Amazon ECS, and automate every release with GitHub Actions.",
                "AWS & DevOps",
                "Intermediate",
                "Arjun Mehta"
        );
        addLesson(awsCourse.getId(), "Amazon ECR Image Registry",
                "Create a private ECR repository, authenticate Docker using 'aws ecr get-login-password', tag your local image with the ECR URI, and run 'docker push' to store versioned container images securely.",
                15);
        addLesson(awsCourse.getId(), "ECS Cluster, Task Definition & Service",
                "An ECS Cluster provides compute (Fargate or EC2). A Task Definition acts like a blueprint specifying your ECR image, CPU/memory, and ports. An ECS Service keeps the desired number of tasks running behind a load balancer.",
                20);
        addLesson(awsCourse.getId(), "VPC Networking & Security Groups",
                "Place tasks in VPC subnets and allow inbound traffic on your container port (8080) from your Application Load Balancer (or browser for quick demos) using tightly scoped Security Groups.",
                15);
        addLesson(awsCourse.getId(), "Automating Releases with GitHub Actions",
                "Trigger a workflow on git push to main: checkout code, build with Maven, authenticate to AWS, build and push the Docker image to ECR, and force a new ECS service deployment.",
                18);

        // Pre-seed a bit of progress for the default demo student (Venkatesh)
        markLessonComplete("stu-1", m1.getId(), true);
        markLessonComplete("stu-1", m2.getId(), true);
        markLessonComplete("stu-1", d1.getId(), true);
    }

    public List<Course> findAllCourses() {
        List<Course> list = new ArrayList<>(courses.values());
        list.sort(Comparator.comparingInt(Course::getId));
        return list;
    }

    public Course findCourseById(int id) {
        return courses.get(id);
    }

    public Course createCourse(String title, String description, String category, String level, String instructor) {
        int id = courseIdSeq.getAndIncrement();
        Course course = new Course(id, title, description, category, level, instructor);
        courses.put(id, course);
        return course;
    }

    public boolean updateCourse(int id, String title, String description, String category, String level, String instructor) {
        Course course = courses.get(id);
        if (course == null) {
            return false;
        }
        course.setTitle(title);
        course.setDescription(description);
        course.setCategory(category);
        course.setLevel(level);
        course.setInstructor(instructor);
        return true;
    }

    public boolean deleteCourse(int id) {
        Course removed = courses.remove(id);
        if (removed == null) {
            return false;
        }
        for (Lesson lesson : removed.getLessons()) {
            for (Set<Integer> completed : completedLessonsByStudent.values()) {
                completed.remove(lesson.getId());
            }
        }
        return true;
    }

    public Lesson addLesson(int courseId, String title, String content, int durationMinutes) {
        Course course = courses.get(courseId);
        if (course == null) {
            return null;
        }
        Lesson lesson = new Lesson(lessonIdSeq.getAndIncrement(), title, content, durationMinutes);
        course.addLesson(lesson);
        return lesson;
    }

    public boolean deleteLesson(int courseId, int lessonId) {
        Course course = courses.get(courseId);
        if (course == null) {
            return false;
        }
        boolean removed = course.removeLesson(lessonId);
        if (removed) {
            for (Set<Integer> completed : completedLessonsByStudent.values()) {
                completed.remove(lessonId);
            }
        }
        return removed;
    }

    public void markLessonComplete(String studentId, int lessonId, boolean completed) {
        Set<Integer> set = completedLessonsByStudent.computeIfAbsent(studentId, k -> ConcurrentHashMap.newKeySet());
        if (completed) {
            set.add(lessonId);
        } else {
            set.remove(lessonId);
        }
    }

    public boolean isLessonCompleted(String studentId, int lessonId) {
        Set<Integer> set = completedLessonsByStudent.get(studentId);
        return set != null && set.contains(lessonId);
    }

    public Set<Integer> getCompletedLessonIds(String studentId) {
        Set<Integer> set = completedLessonsByStudent.get(studentId);
        if (set == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(set);
    }

    public Map<String, String> getStudents() {
        return Collections.unmodifiableMap(students);
    }

    public String getStudentName(String studentId) {
        return students.getOrDefault(studentId, "Venkatesh");
    }

    public List<LmsModule> getModules() {
        return Collections.unmodifiableList(modules);
    }
}
