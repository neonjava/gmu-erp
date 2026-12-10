package in.neonjava.erp.web;

import in.neonjava.erp.model.*;
import in.neonjava.erp.repo.CourseRepository;
import in.neonjava.erp.repo.RegistrationRepository;
import in.neonjava.erp.security.CurrentUserService;
import in.neonjava.erp.service.NoteService;
import in.neonjava.erp.service.QuizForm;
import in.neonjava.erp.service.QuizService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Faculty pages for notes (PDF uploads) and quizzes. A faculty member can only touch courses they teach. */
@Controller
@RequestMapping("/faculty")
public class FacultyLearningController {

    private final CurrentUserService currentUser;
    private final CourseRepository courses;
    private final RegistrationRepository registrations;
    private final NoteService notes;
    private final QuizService quizzes;

    public FacultyLearningController(CurrentUserService currentUser, CourseRepository courses,
                                     RegistrationRepository registrations, NoteService notes, QuizService quizzes) {
        this.currentUser = currentUser;
        this.courses = courses;
        this.registrations = registrations;
        this.notes = notes;
        this.quizzes = quizzes;
    }

    private Course myCourse(Long id) {
        Faculty me = currentUser.requireFaculty();
        Course c = courses.findById(id).orElseThrow(() -> new IllegalArgumentException("Course not found"));
        if (c.getFaculty() == null || !c.getFaculty().getId().equals(me.getId())) {
            throw new AccessDeniedException("You do not teach " + c.getCode());
        }
        return c;
    }

    private CourseNote myNote(Long id) {
        CourseNote n = notes.get(id);
        myCourse(n.getCourse().getId());
        return n;
    }

    private Quiz myQuiz(Long id) {
        Quiz q = quizzes.get(id);
        myCourse(q.getCourse().getId());
        return q;
    }

    // ---------- Notes ----------

    @GetMapping("/courses/{id}/notes")
    public String notesPage(@PathVariable Long id, Model model) {
        Course c = myCourse(id);
        model.addAttribute("course", c);
        model.addAttribute("notes", notes.infoFor(List.of(c)));
        model.addAttribute("maxMb", NoteService.MAX_BYTES / (1024 * 1024));
        return "faculty/notes";
    }

    @PostMapping("/courses/{id}/notes")
    public String uploadNote(@PathVariable Long id, @RequestParam(required = false) String title,
                             @RequestParam(required = false) MultipartFile file, RedirectAttributes ra) {
        Course c = myCourse(id);
        try {
            CourseNote n = notes.upload(c, title, file);
            ra.addFlashAttribute("success", "Uploaded " + n.getTitle() + ". Registered students can read it now.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/faculty/courses/" + id + "/notes";
    }

    /** A file over the size limit is rejected before the method above runs, so it is handled here. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String tooBig(MaxUploadSizeExceededException e, jakarta.servlet.http.HttpServletRequest req, RedirectAttributes ra) {
        ra.addFlashAttribute("error", "That file is larger than 10 MB");
        String uri = req.getRequestURI().substring(req.getContextPath().length());
        return "redirect:" + (uri.matches("/faculty/courses/\\d+/notes") ? uri : "/faculty/courses");
    }

    @GetMapping("/notes/{noteId}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long noteId) {
        return pdf(myNote(noteId));
    }

    static ResponseEntity<byte[]> pdf(CourseNote n) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", ContentDisposition.inline().filename(n.getFileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "private, max-age=300")
                .body(n.getData());
    }

    @PostMapping("/notes/{noteId}/delete")
    public String deleteNote(@PathVariable Long noteId, RedirectAttributes ra) {
        CourseNote n = myNote(noteId);
        Long courseId = n.getCourse().getId();
        notes.delete(n);
        ra.addFlashAttribute("success", "Deleted " + n.getTitle());
        return "redirect:/faculty/courses/" + courseId + "/notes";
    }

    // ---------- Quizzes ----------

    @GetMapping("/courses/{id}/quizzes")
    public String quizzesPage(@PathVariable Long id, Model model) {
        Course c = myCourse(id);
        List<Quiz> list = quizzes.forCourses(List.of(c));
        model.addAttribute("course", c);
        model.addAttribute("quizzes", list);
        model.addAttribute("taken", list.stream().collect(java.util.stream.Collectors.toMap(Quiz::getId, q -> quizzes.attemptsOf(q).size())));
        return "faculty/quizzes";
    }

    @GetMapping("/courses/{id}/quizzes/new")
    public String newQuiz(@PathVariable Long id, Model model) {
        model.addAttribute("course", myCourse(id));
        model.addAttribute("form", new QuizForm());
        return "faculty/quiz-form";
    }

    @PostMapping("/courses/{id}/quizzes")
    public String createQuiz(@PathVariable Long id, @ModelAttribute("form") QuizForm form, Model model, RedirectAttributes ra) {
        Course c = myCourse(id);
        try {
            Quiz q = quizzes.create(c, form);
            ra.addFlashAttribute("success", "Quiz created. Registered students can take it now.");
            return "redirect:/faculty/quizzes/" + q.getId();
        } catch (IllegalArgumentException e) {
            // Show the form again with everything that was typed.
            model.addAttribute("course", c);
            model.addAttribute("error", e.getMessage());
            return "faculty/quiz-form";
        }
    }

    @GetMapping("/quizzes/{quizId}")
    public String quizDetail(@PathVariable Long quizId, Model model) {
        Quiz q = myQuiz(quizId);
        model.addAttribute("quiz", q);
        model.addAttribute("course", q.getCourse());
        model.addAttribute("questions", quizzes.questionsOf(q));
        model.addAttribute("attempts", quizzes.attemptsOf(q));
        model.addAttribute("enrolled", registrations.countByCourse(q.getCourse()));
        model.addAttribute("total", QuizService.TOTAL);
        return "faculty/quiz";
    }

    @PostMapping("/quizzes/{quizId}/delete")
    public String deleteQuiz(@PathVariable Long quizId, RedirectAttributes ra) {
        Quiz q = myQuiz(quizId);
        Long courseId = q.getCourse().getId();
        quizzes.delete(q);
        ra.addFlashAttribute("success", "Deleted the quiz and its scores");
        return "redirect:/faculty/courses/" + courseId + "/quizzes";
    }
}
