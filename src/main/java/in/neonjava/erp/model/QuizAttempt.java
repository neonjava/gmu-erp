package in.neonjava.erp.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A student's one attempt at a quiz. The answers are kept as JSON ({"questionId": "answer"}). */
@Entity
@Table(name = "quiz_attempts",
       uniqueConstraints = @UniqueConstraint(columnNames = {"quiz_id", "student_id"}))
public class QuizAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    @ManyToOne(optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    private int score;

    @Column(length = 8000)
    private String answers;

    private LocalDateTime takenAt = LocalDateTime.now();

    public QuizAttempt() {}

    public QuizAttempt(Quiz quiz, Student student, int score, String answers) {
        this.quiz = quiz;
        this.student = student;
        this.score = score;
        this.answers = answers;
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public Student getStudent() { return student; }
    public int getScore() { return score; }
    public String getAnswers() { return answers; }
    public LocalDateTime getTakenAt() { return takenAt; }
}
