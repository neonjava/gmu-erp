package in.neonjava.erp;

import in.neonjava.erp.model.*;
import in.neonjava.erp.repo.*;
import in.neonjava.erp.service.NoteService;
import in.neonjava.erp.service.QuizForm;
import in.neonjava.erp.service.QuizService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import({QuizService.class, NoteService.class})
class LearningTest {

    @Autowired QuizService quizzes;
    @Autowired NoteService notes;
    @Autowired CourseRepository courses;
    @Autowired StudentRepository students;
    @Autowired RegistrationRepository registrations;
    @Autowired CourseNoteRepository noteRepo;

    Course course, other;
    Student registered, outsider;

    @BeforeEach
    void setUp() {
        course = new Course(); course.setCode("T101"); course.setName("Testing"); course = courses.save(course);
        other = new Course(); other.setCode("T102"); other.setName("Other"); other = courses.save(other);
        registered = student("U1");
        outsider = student("U2");
        registrations.save(new Registration(registered, course));
    }

    Student student(String usn) {
        Student s = new Student(); s.setUsn(usn); s.setName("Student " + usn); s.setSemester(3); s.setSection("A");
        return students.save(s);
    }

    QuizForm filled() {
        QuizForm f = new QuizForm();
        f.setTitle("Unit 1");
        for (int i = 0; i < 5; i++) {
            f.getMcqQ().set(i, "MCQ " + i); f.getMcqA().set(i, "a" + i); f.getMcqB().set(i, "b" + i);
            f.getMcqC().set(i, "c" + i); f.getMcqD().set(i, "d" + i); f.getMcqCorrect().set(i, "B");
            f.getFillQ().set(i, "Fill ____ " + i); f.getFillA().set(i, "word" + i + "|alt" + i);
            f.getMatchLeft().set(i, "L" + i); f.getMatchRight().set(i, "R" + i);
            f.getShortQ().set(i, "Short " + i); f.getShortA().set(i, "Ans " + i);
        }
        return f;
    }

    /** The right answer for every question of the quiz. */
    Map<String, String> perfect(Quiz q) {
        Map<String, String> a = new HashMap<>();
        for (QuizQuestion x : quizzes.questionsOf(q)) a.put(String.valueOf(x.getId()), x.getAnswer().split("\\|")[0]);
        return a;
    }

    @Test
    void aQuizHasTwentyQuestionsInFourKinds() {
        Quiz q = quizzes.create(course, filled());
        List<QuizQuestion> all = quizzes.questionsOf(q);
        assertEquals(20, all.size());
        for (QuestionType t : QuestionType.values()) assertEquals(5, all.stream().filter(x -> x.getType() == t).count(), t.name());
        assertEquals(List.of("R0", "R1", "R2", "R3", "R4"), QuizService.matchChoices(all));
    }

    @Test
    void anIncompleteFormIsRefusedWithTheFieldNamed() {
        QuizForm f = filled();
        f.getFillA().set(2, "  ");
        var ex = assertThrows(IllegalArgumentException.class, () -> quizzes.create(course, f));
        assertEquals("Fill in the blank 3: answer is empty", ex.getMessage());
        assertTrue(quizzes.forCourses(List.of(course)).isEmpty(), "nothing is saved when a question is missing");
    }

    @Test
    void theCorrectMcqLetterAndMatchRightItemsAreChecked() {
        QuizForm f = filled();
        f.getMcqCorrect().set(0, "E");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> quizzes.create(course, f)).getMessage().contains("A, B, C or D"));
        QuizForm g = filled();
        g.getMatchRight().set(1, "r0 ");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> quizzes.create(course, g)).getMessage().contains("are the same"));
    }

    @Test
    void allCorrectScoresTwentyAndEveryMistakeCostsOneMark() {
        Quiz q = quizzes.create(course, filled());
        Map<String, String> answers = perfect(q);
        QuizQuestion mcq = quizzes.questionsOf(q).get(0);
        answers.put(String.valueOf(mcq.getId()), "C");                          // wrong option
        QuizQuestion fill = quizzes.questionsOf(q).get(5);
        answers.put(String.valueOf(fill.getId()), "  ALT0 ");                   // other accepted answer, odd case and spaces: right
        QuizQuestion shortQ = quizzes.questionsOf(q).get(15);
        answers.remove(String.valueOf(shortQ.getId()));                         // left empty
        assertEquals(18, quizzes.submit(q, registered, answers).getScore());
    }

    @Test
    void oneAttemptOnlyAndOnlyForRegisteredStudents() {
        Quiz q = quizzes.create(course, filled());
        assertEquals(20, quizzes.submit(q, registered, perfect(q)).getScore());
        assertEquals("You have already taken this quiz",
                assertThrows(IllegalArgumentException.class, () -> quizzes.submit(q, registered, perfect(q))).getMessage());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> quizzes.submit(q, outsider, perfect(q))).getMessage().startsWith("Register for T101"));
        assertEquals(1, quizzes.attemptsOf(q).size());
    }

    @Test
    void markingIgnoresCaseSpacesAndAFinalFullStop() {
        QuizQuestion q = new QuizQuestion(null, 1, QuestionType.SHORT, "?", null, "Garbage  Collector");
        assertTrue(QuizService.isCorrect(q, " garbage collector. "));
        assertFalse(QuizService.isCorrect(q, "garbage"));
        assertFalse(QuizService.isCorrect(q, null));
        QuizQuestion m = new QuizQuestion(null, 1, QuestionType.MCQ, "?", "a\nb\nc\nd", "B");
        assertTrue(QuizService.isCorrect(m, "b"));
        assertFalse(QuizService.isCorrect(m, "A"));
    }

    // ---------- Notes ----------

    static final byte[] PDF = "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes();

    @Test
    void aRealPdfIsStoredAndListedWithoutItsBytes() {
        CourseNote n = notes.upload(course, "  Unit   1 ", new MockMultipartFile("file", "unit1.pdf", "application/pdf", PDF));
        assertEquals("Unit 1", n.getTitle());
        var info = notes.infoFor(List.of(course));
        assertEquals(1, info.size());
        assertEquals(PDF.length, info.get(0).getSize());
        assertArrayEquals(PDF, notes.get(n.getId()).getData());
        assertTrue(notes.infoFor(List.of(other)).isEmpty());
    }

    @Test
    void theTitleDefaultsToTheFileName() {
        assertEquals("week2", notes.upload(course, "", new MockMultipartFile("file", "week2.PDF", "application/pdf", PDF)).getTitle());
    }

    @Test
    void onlyRealPdfsAreAccepted() {
        assertThrows(IllegalArgumentException.class, () -> notes.upload(course, "x", new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0])));
        assertEquals("Only PDF files can be uploaded",
                assertThrows(IllegalArgumentException.class, () -> notes.upload(course, "x", new MockMultipartFile("file", "a.docx", "application/pdf", PDF))).getMessage());
        assertEquals("That file is not a real PDF",
                assertThrows(IllegalArgumentException.class, () -> notes.upload(course, "x", new MockMultipartFile("file", "a.pdf", "application/pdf", "<html>hi</html>".getBytes()))).getMessage());
        assertEquals(0, noteRepo.count());
    }
}
