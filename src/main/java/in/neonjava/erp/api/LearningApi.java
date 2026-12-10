package in.neonjava.erp.api;

import in.neonjava.erp.model.*;
import in.neonjava.erp.repo.CourseNoteRepository;
import in.neonjava.erp.repo.RegistrationRepository;
import in.neonjava.erp.security.CurrentUserService;
import in.neonjava.erp.service.NoteService;
import in.neonjava.erp.service.QuizService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** What students see of notes and quizzes: only for courses they are registered in. */
@RestController
@RequestMapping("/api/student")
public class LearningApi {

    public record NoteRow(Long id, String title, String fileName, long size, LocalDateTime uploadedAt,
                          String courseCode, String courseName) {}

    public record QuizRow(Long id, String title, String courseCode, String courseName, LocalDateTime createdAt,
                          int total, Integer score, LocalDateTime takenAt) {}

    public record Question(Long id, int number, String type, String typeLabel, String prompt, List<String> options,
                           String correct, String given, Boolean right) {}

    public record QuizDetail(Long id, String title, String courseCode, String courseName, int total, Integer score,
                             List<String> matchChoices, List<Question> questions) {}

    private final CurrentUserService currentUser;
    private final RegistrationRepository registrations;
    private final NoteService notes;
    private final QuizService quizzes;

    public LearningApi(CurrentUserService currentUser, RegistrationRepository registrations, NoteService notes, QuizService quizzes) {
        this.currentUser = currentUser;
        this.registrations = registrations;
        this.notes = notes;
        this.quizzes = quizzes;
    }

    private List<Course> myCourses(Student s) {
        return registrations.findByStudent(s).stream().map(Registration::getCourse).toList();
    }

    // ---------- Notes ----------

    @GetMapping("/notes")
    public List<NoteRow> notes() {
        List<Course> mine = myCourses(currentUser.requireStudent());
        Map<Long, Course> byId = mine.stream().collect(Collectors.toMap(Course::getId, c -> c));
        return notes.infoFor(mine).stream().map(n -> {
            Course c = byId.get(n.getCourseId());
            return new NoteRow(n.getId(), n.getTitle(), n.getFileName(), n.getSize(), n.getUploadedAt(), c.getCode(), c.getName());
        }).toList();
    }

    @GetMapping("/notes/{id}/file")
    public ResponseEntity<byte[]> noteFile(@PathVariable Long id) {
        Student s = currentUser.requireStudent();
        CourseNote n = notes.get(id);
        if (!registrations.existsByStudentAndCourse(s, n.getCourse())) {
            throw new AccessDeniedException("Register for " + n.getCourse().getCode() + " to read these notes");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", ContentDisposition.inline().filename(n.getFileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "private, max-age=300")
                .body(n.getData());
    }

    // ---------- Quizzes ----------

    @GetMapping("/quizzes")
    public List<QuizRow> quizzes() {
        Student s = currentUser.requireStudent();
        Map<Long, QuizAttempt> done = quizzes.attemptsFor(s);
        return quizzes.forCourses(myCourses(s)).stream().map(q -> {
            QuizAttempt a = done.get(q.getId());
            return new QuizRow(q.getId(), q.getTitle(), q.getCourse().getCode(), q.getCourse().getName(), q.getCreatedAt(),
                    QuizService.TOTAL, a == null ? null : a.getScore(), a == null ? null : a.getTakenAt());
        }).toList();
    }

    /** Before the attempt: the questions without answers. After it: the same with the key and what the student wrote. */
    @GetMapping("/quizzes/{id}")
    public QuizDetail quiz(@PathVariable Long id) {
        Student s = currentUser.requireStudent();
        Quiz q = quizzes.get(id);
        if (!quizzes.canTake(s, q)) throw new AccessDeniedException("Register for " + q.getCourse().getCode() + " to take this quiz");
        return detail(q, quizzes.attemptBy(q, s).orElse(null));
    }

    @PostMapping("/quizzes/{id}")
    public QuizDetail submit(@PathVariable Long id, @RequestBody Map<String, Map<String, String>> body) {
        Student s = currentUser.requireStudent();
        Quiz q = quizzes.get(id);
        QuizAttempt a = quizzes.submit(q, s, body.get("answers"));
        return detail(q, a);
    }

    private QuizDetail detail(Quiz q, QuizAttempt attempt) {
        List<QuizQuestion> all = quizzes.questionsOf(q);
        Map<String, String> given = attempt == null ? Map.of() : quizzes.answersOf(attempt);
        List<Question> out = new ArrayList<>();
        for (QuizQuestion x : all) {
            String g = given.get(String.valueOf(x.getId()));
            List<String> opts = x.getType() == QuestionType.MCQ ? Arrays.asList(x.getOptions().split("\n")) : null;
            out.add(new Question(x.getId(), x.getPosition(), x.getType().name(), x.getType().getLabel(), x.getPrompt(), opts,
                    attempt == null ? null : x.getAnswer(), g, attempt == null ? null : QuizService.isCorrect(x, g)));
        }
        return new QuizDetail(q.getId(), q.getTitle(), q.getCourse().getCode(), q.getCourse().getName(), QuizService.TOTAL,
                attempt == null ? null : attempt.getScore(), QuizService.matchChoices(all), out);
    }
}
