package in.neonjava.erp.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.neonjava.erp.model.*;
import in.neonjava.erp.repo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Making quizzes (faculty) and taking them (students). Every question is worth one mark, so a quiz is out of 20. */
@Service
public class QuizService {

    public static final int TOTAL = 4 * QuizForm.EACH;

    private final QuizRepository quizzes;
    private final QuizQuestionRepository questions;
    private final QuizAttemptRepository attempts;
    private final RegistrationRepository registrations;
    private final ObjectMapper json = new ObjectMapper();

    public QuizService(QuizRepository quizzes, QuizQuestionRepository questions, QuizAttemptRepository attempts,
                       RegistrationRepository registrations) {
        this.quizzes = quizzes;
        this.questions = questions;
        this.attempts = attempts;
        this.registrations = registrations;
    }

    // ---------- Making ----------

    @Transactional
    public Quiz create(Course course, QuizForm f) {
        String title = clean(f.getTitle());
        if (title.isEmpty()) throw new IllegalArgumentException("Give the quiz a title");
        List<QuizQuestion> built = new ArrayList<>();
        Quiz quiz = new Quiz();
        quiz.setCourse(course);
        quiz.setTitle(title);
        int n = 0;

        for (int i = 0; i < QuizForm.EACH; i++) {
            String where = "Multiple choice " + (i + 1);
            String q = need(f.getMcqQ(), i, where + ": question");
            String[] opts = {need(f.getMcqA(), i, where + ": option A"), need(f.getMcqB(), i, where + ": option B"),
                    need(f.getMcqC(), i, where + ": option C"), need(f.getMcqD(), i, where + ": option D")};
            String right = need(f.getMcqCorrect(), i, where + ": correct option").toUpperCase();
            if (!right.matches("[A-D]")) throw new IllegalArgumentException(where + ": the correct option must be A, B, C or D");
            built.add(new QuizQuestion(quiz, ++n, QuestionType.MCQ, q, String.join("\n", opts), right));
        }
        for (int i = 0; i < QuizForm.EACH; i++) {
            built.add(new QuizQuestion(quiz, ++n, QuestionType.FILL, need(f.getFillQ(), i, "Fill in the blank " + (i + 1) + ": sentence"),
                    null, need(f.getFillA(), i, "Fill in the blank " + (i + 1) + ": answer")));
        }
        Set<String> rights = new HashSet<>();
        for (int i = 0; i < QuizForm.EACH; i++) {
            String where = "Match the following " + (i + 1);
            String right = need(f.getMatchRight(), i, where + ": right-hand item");
            if (!rights.add(normalize(right))) throw new IllegalArgumentException(where + ": two right-hand items are the same, so the match would be unclear");
            built.add(new QuizQuestion(quiz, ++n, QuestionType.MATCH, need(f.getMatchLeft(), i, where + ": left-hand item"), null, right));
        }
        for (int i = 0; i < QuizForm.EACH; i++) {
            built.add(new QuizQuestion(quiz, ++n, QuestionType.SHORT, need(f.getShortQ(), i, "One-mark question " + (i + 1) + ": question"),
                    null, need(f.getShortA(), i, "One-mark question " + (i + 1) + ": answer")));
        }
        quizzes.save(quiz);
        questions.saveAll(built);
        return quiz;
    }

    private static String clean(String s) { return s == null ? "" : s.trim().replaceAll("\\s+", " "); }

    private static String need(List<String> list, int i, String what) {
        String v = list == null || i >= list.size() ? "" : clean(list.get(i));
        if (v.isEmpty()) throw new IllegalArgumentException(what + " is empty");
        if (v.length() > 400) throw new IllegalArgumentException(what + " is too long (400 characters at most)");
        return v;
    }

    @Transactional
    public void delete(Quiz q) {
        attempts.deleteByQuiz(q);
        questions.deleteByQuiz(q);
        quizzes.delete(q);
    }

    public Quiz get(Long id) {
        return quizzes.findById(id).orElseThrow(() -> new NoSuchElementException("Quiz not found"));
    }

    public List<QuizQuestion> questionsOf(Quiz q) { return questions.findByQuizOrderByPosition(q); }

    public List<Quiz> forCourses(Collection<Course> courses) {
        return courses.isEmpty() ? List.of() : quizzes.findByCourseInOrderByCreatedAtDesc(courses);
    }

    public List<QuizAttempt> attemptsOf(Quiz q) { return attempts.findByQuizOrderByStudentUsn(q); }

    // ---------- Taking ----------

    public Optional<QuizAttempt> attemptBy(Quiz q, Student s) { return attempts.findByQuizAndStudent(q, s); }

    public Map<Long, QuizAttempt> attemptsFor(Student s) {
        Map<Long, QuizAttempt> out = new HashMap<>();
        for (QuizAttempt a : attempts.findByStudent(s)) out.put(a.getQuiz().getId(), a);
        return out;
    }

    public boolean canTake(Student s, Quiz q) {
        return registrations.existsByStudentAndCourse(s, q.getCourse());
    }

    /** Marks the answers and keeps the one allowed attempt. */
    @Transactional
    public QuizAttempt submit(Quiz quiz, Student student, Map<String, String> given) {
        if (!canTake(student, quiz)) throw new IllegalArgumentException("Register for " + quiz.getCourse().getCode() + " to take this quiz");
        if (attempts.findByQuizAndStudent(quiz, student).isPresent()) throw new IllegalArgumentException("You have already taken this quiz");
        Map<String, String> kept = new LinkedHashMap<>();
        int score = 0;
        for (QuizQuestion q : questionsOf(quiz)) {
            String a = given == null ? null : given.get(String.valueOf(q.getId()));
            if (a != null) kept.put(String.valueOf(q.getId()), a.length() > 400 ? a.substring(0, 400) : a);
            if (isCorrect(q, a)) score++;
        }
        try {
            return attempts.saveAndFlush(new QuizAttempt(quiz, student, score, json.writeValueAsString(kept)));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException(e);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new IllegalArgumentException("You have already taken this quiz");   // two submits at the same moment
        }
    }

    public Map<String, String> answersOf(QuizAttempt a) {
        try {
            return json.readValue(a.getAnswers(), new TypeReference<LinkedHashMap<String, String>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    // ---------- Marking ----------

    public static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("[.\\s]+$", "");
    }

    /** MCQ compares the letter. The rest ignore capitals and extra spaces; "a|b" in the key accepts either. */
    public static boolean isCorrect(QuizQuestion q, String given) {
        if (given == null || given.isBlank()) return false;
        if (q.getType() == QuestionType.MCQ) return given.trim().equalsIgnoreCase(q.getAnswer());
        String g = normalize(given);
        for (String alt : q.getAnswer().split("\\|")) {
            if (!normalize(alt).isEmpty() && normalize(alt).equals(g)) return true;
        }
        return false;
    }

    /** The right-hand items of a quiz's match questions in a fixed order that does not follow the left side. */
    public static List<String> matchChoices(List<QuizQuestion> all) {
        List<String> out = new ArrayList<>();
        for (QuizQuestion q : all) if (q.getType() == QuestionType.MATCH) out.add(q.getAnswer());
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }
}
