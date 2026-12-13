import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/*
 * Student Management System - menu driven, object oriented.
 *
 * Class hierarchy (see README.md for the diagram):
 *   interface Reportable
 *   abstract class Person
 *     abstract class Student  (implements Reportable)
 *       UndergraduateStudent
 *       PostgraduateStudent
 *   class Course            (implements Reportable)
 *   class School            - business logic (enrol, grade, search, report)
 *   class DataStore         - reads and writes the data file
 *   class Main              - menu / user interface
 */

// ---------------------------------------------------------------- Reportable
/** Anything that can describe itself as a text report. */
interface Reportable {
    String report();
}

// -------------------------------------------------------------------- Person
/** Base class for any person in the system. */
abstract class Person {
    private final String id;
    private final String name;

    Person(String id, String name) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("ID must not be empty");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Name must not be empty");
        this.id = id.trim();
        this.name = name.trim();
    }

    String getId() { return id; }
    String getName() { return name; }

    /** Each kind of person describes its own role. */
    abstract String getRole();

    @Override
    public String toString() {
        return String.format("%-8s %-20s %s", id, name, getRole());
    }
}

// ------------------------------------------------------------------- Student
/** A student: enrolled courses and grades. Subclasses define the pass mark. */
abstract class Student extends Person implements Reportable {
    /** course code -> grade (null means enrolled but not graded yet). */
    private final Map<String, Double> grades = new LinkedHashMap<>();

    Student(String id, String name) {
        super(id, name);
    }

    /** Minimum grade needed to pass (polymorphic). */
    abstract double getPassMark();

    /** Short code written to the data file, e.g. "UG". */
    abstract String getTypeCode();

    Map<String, Double> getGrades() { return grades; }

    boolean isEnrolledIn(String courseCode) { return grades.containsKey(courseCode); }

    void enrol(String courseCode) { grades.putIfAbsent(courseCode, null); }

    void setGrade(String courseCode, double grade) {
        if (!isEnrolledIn(courseCode)) throw new IllegalStateException("Not enrolled in " + courseCode);
        if (grade < 0 || grade > 100) throw new IllegalArgumentException("Grade must be between 0 and 100");
        grades.put(courseCode, grade);
    }

    /** Average of graded courses, or -1 if nothing graded yet. */
    double getAverage() {
        double sum = 0;
        int count = 0;
        for (Double g : grades.values()) {
            if (g != null) { sum += g; count++; }
        }
        return count == 0 ? -1 : sum / count;
    }

    @Override
    String getRole() { return getTypeCode().equals("UG") ? "Undergraduate" : "Postgraduate"; }

    @Override
    public String report() {
        StringBuilder sb = new StringBuilder();
        sb.append("Student report: ").append(getName()).append(" (").append(getId()).append(")\n");
        sb.append("Level: ").append(getRole()).append("  |  Pass mark: ").append((int) getPassMark()).append("\n");
        if (grades.isEmpty()) {
            sb.append("  (not enrolled in any course)\n");
            return sb.toString();
        }
        for (Map.Entry<String, Double> e : grades.entrySet()) {
            Double g = e.getValue();
            String result = g == null ? "not graded" : String.format("%.1f  %s", g, g >= getPassMark() ? "PASS" : "FAIL");
            sb.append(String.format("  %-8s %s%n", e.getKey(), result));
        }
        double avg = getAverage();
        sb.append(avg < 0 ? "  Average: n/a\n" : String.format("  Average: %.1f%n", avg));
        return sb.toString();
    }
}

class UndergraduateStudent extends Student {
    UndergraduateStudent(String id, String name) { super(id, name); }
    @Override double getPassMark() { return 40; }
    @Override String getTypeCode() { return "UG"; }
}

class PostgraduateStudent extends Student {
    PostgraduateStudent(String id, String name) { super(id, name); }
    @Override double getPassMark() { return 50; }
    @Override String getTypeCode() { return "PG"; }
}

// -------------------------------------------------------------------- Course
class Course implements Reportable {
    private final String code;
    private final String title;
    private final School school;

    Course(String code, String title, School school) {
        if (code == null || code.isBlank()) throw new IllegalArgumentException("Course code must not be empty");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Course title must not be empty");
        this.code = code.trim().toUpperCase();
        this.title = title.trim();
        this.school = school;
    }

    String getCode() { return code; }
    String getTitle() { return title; }

    @Override
    public String report() {
        List<Student> enrolled = new ArrayList<>();
        for (Student s : school.getStudents()) {
            if (s.isEnrolledIn(code)) enrolled.add(s);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Course report: ").append(code).append(" - ").append(title).append("\n");
        if (enrolled.isEmpty()) {
            sb.append("  (no students enrolled)\n");
            return sb.toString();
        }
        double sum = 0, best = -1;
        int graded = 0, passed = 0;
        String bestName = "";
        for (Student s : enrolled) {
            Double g = s.getGrades().get(code);
            String result = g == null ? "not graded" : String.format("%.1f  %s", g, g >= s.getPassMark() ? "PASS" : "FAIL");
            sb.append(String.format("  %-8s %-20s %s%n", s.getId(), s.getName(), result));
            if (g != null) {
                graded++;
                sum += g;
                if (g >= s.getPassMark()) passed++;
                if (g > best) { best = g; bestName = s.getName(); }
            }
        }
        sb.append("  Enrolled: ").append(enrolled.size()).append("  Graded: ").append(graded).append("\n");
        if (graded > 0) {
            sb.append(String.format("  Average: %.1f  Passed: %d/%d  Top: %s (%.1f)%n",
                    sum / graded, passed, graded, bestName, best));
        }
        return sb.toString();
    }

    @Override
    public String toString() { return String.format("%-8s %s", code, title); }
}

// -------------------------------------------------------------------- School
/** Holds all data and implements enrol / grade / search / report. */
class School {
    private final Map<String, Student> students = new TreeMap<>();
    private final Map<String, Course> courses = new TreeMap<>();

    java.util.Collection<Student> getStudents() { return students.values(); }
    java.util.Collection<Course> getCourses() { return courses.values(); }
    Student getStudent(String id) { return students.get(id.trim()); }
    Course getCourse(String code) { return courses.get(code.trim().toUpperCase()); }

    boolean addStudent(Student s) {
        if (students.containsKey(s.getId())) return false;
        students.put(s.getId(), s);
        return true;
    }

    boolean addCourse(String code, String title) {
        Course c = new Course(code, title, this);
        if (courses.containsKey(c.getCode())) return false;
        courses.put(c.getCode(), c);
        return true;
    }

    /** Enrols a student; returns an error message, or null on success. */
    String enrol(String studentId, String courseCode) {
        Student s = getStudent(studentId);
        if (s == null) return "No student with ID " + studentId;
        Course c = getCourse(courseCode);
        if (c == null) return "No course with code " + courseCode;
        if (s.isEnrolledIn(c.getCode())) return s.getName() + " is already enrolled in " + c.getCode();
        s.enrol(c.getCode());
        return null;
    }

    /** Records a grade; returns an error message, or null on success. */
    String grade(String studentId, String courseCode, double grade) {
        Student s = getStudent(studentId);
        if (s == null) return "No student with ID " + studentId;
        Course c = getCourse(courseCode);
        if (c == null) return "No course with code " + courseCode;
        if (!s.isEnrolledIn(c.getCode())) return s.getName() + " is not enrolled in " + c.getCode();
        s.setGrade(c.getCode(), grade);
        return null;
    }

    /** Search by exact ID or by part of the name (case-insensitive). */
    List<Student> search(String query) {
        String q = query.trim().toLowerCase();
        List<Student> result = new ArrayList<>();
        for (Student s : students.values()) {
            if (s.getId().toLowerCase().equals(q) || s.getName().toLowerCase().contains(q)) {
                result.add(s);
            }
        }
        result.sort(Comparator.comparing(Student::getName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    /** School-wide summary report. */
    String summaryReport() {
        StringBuilder sb = new StringBuilder("School summary\n");
        sb.append("  Students: ").append(students.size()).append("  Courses: ").append(courses.size()).append("\n");
        List<Student> ranked = new ArrayList<>();
        for (Student s : students.values()) {
            if (s.getAverage() >= 0) ranked.add(s);
        }
        ranked.sort(Comparator.comparingDouble(Student::getAverage).reversed());
        if (ranked.isEmpty()) {
            sb.append("  No grades recorded yet.\n");
        } else {
            sb.append("  Ranking by average grade:\n");
            int rank = 1;
            for (Student s : ranked) {
                sb.append(String.format("   %d. %-20s %5.1f%n", rank++, s.getName(), s.getAverage()));
            }
        }
        return sb.toString();
    }
}

// ----------------------------------------------------------------- DataStore
/**
 * Reads and writes the data file. Plain text, one record per line:
 *   C|CS101|Intro to Programming
 *   S|UG|1001|Asha Rao|CS101=78.5;MA101=
 */
class DataStore {
    private final Path path;

    DataStore(String fileName) {
        this.path = Paths.get(fileName);
    }

    Path getPath() { return path; }

    void save(School school) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (Course c : school.getCourses()) {
                w.write("C|" + clean(c.getCode()) + "|" + clean(c.getTitle()));
                w.newLine();
            }
            for (Student s : school.getStudents()) {
                StringBuilder enrol = new StringBuilder();
                for (Map.Entry<String, Double> e : s.getGrades().entrySet()) {
                    if (enrol.length() > 0) enrol.append(';');
                    enrol.append(e.getKey()).append('=').append(e.getValue() == null ? "" : e.getValue());
                }
                w.write("S|" + s.getTypeCode() + "|" + clean(s.getId()) + "|" + clean(s.getName()) + "|" + enrol);
                w.newLine();
            }
        }
    }

    /** Loads the file if it exists; bad lines are skipped with a warning. */
    School load() throws IOException {
        School school = new School();
        if (!Files.exists(path)) return school;
        try (BufferedReader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = r.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                try {
                    parseLine(school, line);
                } catch (RuntimeException ex) {
                    System.out.println("Warning: skipped line " + lineNo + " (" + ex.getMessage() + ")");
                }
            }
        }
        return school;
    }

    private void parseLine(School school, String line) {
        String[] p = line.split("\\|", -1);
        if (p[0].equals("C") && p.length >= 3) {
            school.addCourse(p[1], p[2]);
        } else if (p[0].equals("S") && p.length >= 5) {
            Student s = p[1].equals("PG") ? new PostgraduateStudent(p[2], p[3]) : new UndergraduateStudent(p[2], p[3]);
            if (!p[4].isEmpty()) {
                for (String part : p[4].split(";")) {
                    String[] kv = part.split("=", -1);
                    s.enrol(kv[0]);
                    if (kv.length > 1 && !kv[1].isEmpty()) s.setGrade(kv[0], Double.parseDouble(kv[1]));
                }
            }
            school.addStudent(s);
        } else {
            throw new IllegalArgumentException("unrecognised record");
        }
    }

    /** The file uses | and ; as separators, so remove them from user text. */
    private static String clean(String text) {
        return text.replace('|', '/').replace(';', ',').replace('=', '-');
    }
}

// ---------------------------------------------------------------------- Main
public class Main {
    private static final java.util.Scanner in = new java.util.Scanner(System.in);

    public static void main(String[] args) {
        String file = args.length > 0 ? args[0] : "students.dat";
        DataStore store = new DataStore(file);
        School school;
        try {
            school = store.load();
            System.out.println("Data file: " + store.getPath().toAbsolutePath());
            System.out.println("Loaded " + school.getStudents().size() + " student(s) and "
                    + school.getCourses().size() + " course(s).");
        } catch (IOException e) {
            System.out.println("Could not read data file (" + e.getMessage() + "). Starting empty.");
            school = new School();
        }

        boolean running = true;
        while (running) {
            printMenu();
            String choice = prompt("Choose an option: ");
            if (choice == null) choice = "0"; // end of input
            switch (choice.trim()) {
                case "1": addStudent(school); break;
                case "2": addCourse(school); break;
                case "3": enrol(school); break;
                case "4": grade(school); break;
                case "5": search(school); break;
                case "6": studentReport(school); break;
                case "7": courseReport(school); break;
                case "8": System.out.println(school.summaryReport()); break;
                case "9": listAll(school); break;
                case "0": running = false; break;
                default: System.out.println("Invalid option, try again.");
            }
            if (running && !choice.trim().equals("0")) save(store, school);
        }
        save(store, school);
        System.out.println("Data saved to " + store.getPath() + ". Goodbye!");
    }

    private static void printMenu() {
        System.out.println();
        System.out.println("===== Student Management System =====");
        System.out.println("1. Add student");
        System.out.println("2. Add course");
        System.out.println("3. Enrol student in course");
        System.out.println("4. Record grade");
        System.out.println("5. Search students");
        System.out.println("6. Student report");
        System.out.println("7. Course report");
        System.out.println("8. School summary report");
        System.out.println("9. List students and courses");
        System.out.println("0. Save and exit");
    }

    private static void addStudent(School school) {
        String id = prompt("Student ID: ");
        String name = prompt("Name: ");
        String level = prompt("Level (U = undergraduate, P = postgraduate): ");
        if (id == null || name == null || level == null) return;
        try {
            Student s = level.trim().equalsIgnoreCase("P")
                    ? new PostgraduateStudent(id, name) : new UndergraduateStudent(id, name);
            System.out.println(school.addStudent(s) ? "Added: " + s : "A student with ID " + id.trim() + " already exists.");
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void addCourse(School school) {
        String code = prompt("Course code: ");
        String title = prompt("Course title: ");
        if (code == null || title == null) return;
        try {
            System.out.println(school.addCourse(code, title) ? "Course added." : "That course code already exists.");
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void enrol(School school) {
        String id = prompt("Student ID: ");
        String code = prompt("Course code: ");
        if (id == null || code == null) return;
        String error = school.enrol(id, code);
        System.out.println(error == null ? "Enrolled." : "Error: " + error);
    }

    private static void grade(School school) {
        String id = prompt("Student ID: ");
        String code = prompt("Course code: ");
        String text = prompt("Grade (0-100): ");
        if (id == null || code == null || text == null) return;
        try {
            String error = school.grade(id, code, Double.parseDouble(text.trim()));
            System.out.println(error == null ? "Grade recorded." : "Error: " + error);
        } catch (NumberFormatException e) {
            System.out.println("Error: grade must be a number.");
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void search(School school) {
        String q = prompt("Search by ID or part of name: ");
        if (q == null || q.isBlank()) return;
        List<Student> found = school.search(q);
        if (found.isEmpty()) {
            System.out.println("No students found.");
        } else {
            System.out.println(found.size() + " found:");
            found.forEach(s -> System.out.println("  " + s));
        }
    }

    private static void studentReport(School school) {
        String id = prompt("Student ID: ");
        if (id == null) return;
        Student s = school.getStudent(id);
        System.out.println(s == null ? "No student with ID " + id.trim() : s.report());
    }

    private static void courseReport(School school) {
        String code = prompt("Course code: ");
        if (code == null) return;
        Course c = school.getCourse(code);
        System.out.println(c == null ? "No course with code " + code.trim() : c.report());
    }

    private static void listAll(School school) {
        System.out.println("Students:");
        if (school.getStudents().isEmpty()) System.out.println("  (none)");
        school.getStudents().forEach(s -> System.out.println("  " + s));
        System.out.println("Courses:");
        if (school.getCourses().isEmpty()) System.out.println("  (none)");
        school.getCourses().forEach(c -> System.out.println("  " + c));
    }

    private static void save(DataStore store, School school) {
        try {
            store.save(school);
        } catch (IOException e) {
            System.out.println("Warning: could not save data (" + e.getMessage() + ")");
        }
    }

    /** Prints a prompt and reads a line; returns null at end of input. */
    private static String prompt(String text) {
        System.out.print(text);
        return in.hasNextLine() ? in.nextLine() : null;
    }
}