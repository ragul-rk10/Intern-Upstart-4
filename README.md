# Intern-Upstart-4
Capstone: student management system

# Student Management System (Java)

A menu-driven console application for managing students and courses, built
with object-oriented design. It can enrol students, record grades, search,
produce reports, and it saves everything to a data file between runs.

## How to run

Requires JDK 11 or newer.

```bash
javac Main.java
java Main                 # uses students.dat in the current folder
java Main mydata.dat      # or choose your own data file
```

The data file is created automatically the first time you add something and
is reloaded on the next start.

## Menu

| Option | What it does |
|---|---|
| 1 | Add a student (undergraduate or postgraduate) |
| 2 | Add a course |
| 3 | Enrol a student in a course |
| 4 | Record a grade (0-100) for an enrolled student |
| 5 | Search students by ID or part of the name |
| 6 | Student report (grades, pass/fail, average) |
| 7 | Course report (who is enrolled, average, pass count, top student) |
| 8 | School summary (ranking by average grade) |
| 9 | List all students and courses |
| 0 | Save and exit |

Data is saved after every change, not only on exit.

## Class hierarchy

```
interface Reportable                  report()
   ^                ^
   |                |
abstract Person    Course             (Course implements Reportable)
 (id, name, getRole())
   ^
   |
abstract Student  ------ implements Reportable
 (grades map, getPassMark(), getTypeCode())
   ^                 ^
   |                 |
UndergraduateStudent  PostgraduateStudent
 (pass mark 40)        (pass mark 50)

School      - owns the students and courses; enrol, grade, search, summary
DataStore   - reads and writes the data file
Main        - the menu and user input
```

- **`Reportable` (interface):** one method, `report()`. Both `Student` and
  `Course` implement it, so each knows how to describe itself.
- **`Person` (abstract class):** shared `id` and `name`, plus an abstract
  `getRole()` so every subclass must describe its role.
- **`Student` (abstract class):** holds the enrolled courses and grades and
  builds the student report. It leaves `getPassMark()` and `getTypeCode()`
  abstract.
- **`UndergraduateStudent` / `PostgraduateStudent`:** the concrete types.
  They differ only in pass mark (40 vs 50), which is polymorphism: the same
  report code prints PASS or FAIL correctly for each kind of student.
- **`School`:** the business logic, kept apart from the menu so it does not
  depend on console input or output.
- **`DataStore`:** all file handling lives here. `Main` and `School` never
  touch files directly.

## Data file format

Plain text, one record per line, fields separated by `|`:

```
C|CS101|Intro to Programming
S|UG|1001|Asha Rao|CS101=78.5;MA101=
S|PG|2001|Ravi Kumar|CS101=62.0
```

`C` is a course. `S` is a student: type (`UG` or `PG`), ID, name, then
`course=grade` pairs (an empty grade means enrolled but not graded yet).

## Design decisions

- **Abstract class plus interface:** the brief asks for either; I used both
  because they do different jobs. The abstract classes share state and
  behaviour, and the interface gives unrelated types (`Student`, `Course`) a
  common ability.
- **One grade map per student:** `Map<String, Double>` from course code to
  grade, where `null` means enrolled but not graded. This gives enrolment
  and grades in one structure, so a grade cannot exist without an enrolment.
- **Validation:** empty IDs or names, grades outside 0-100, duplicate IDs
  or course codes, and unknown students or courses are rejected with a
  message instead of crashing.
- **Resilient loading:** a damaged line in the data file is skipped with a
  warning rather than stopping the program.
- **Separator characters:** `|`, `;` and `=` are replaced in names and
  titles when saving, since the file format uses them.
- **Single source file:** all classes are in `Main.java` to keep it easy to
  compile and review. Only `Main` is public; splitting each class into its
  own file would need no code changes.
