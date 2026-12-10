package in.neonjava.erp.model;

import jakarta.persistence.*;

/**
 * One mark each. What the columns hold depends on the type:
 * MCQ: prompt, options (four lines), answer = the letter A to D.
 * FILL and SHORT: prompt, answer (write "a|b" to accept either).
 * MATCH: prompt = the left-hand item, answer = the item it matches.
 */
@Entity
@Table(name = "quiz_questions")
public class QuizQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuestionType type;

    @Column(nullable = false, length = 500)
    private String prompt;

    @Column(length = 1000)
    private String options;

    @Column(nullable = false, length = 500)
    private String answer;

    public QuizQuestion() {}

    public QuizQuestion(Quiz quiz, int position, QuestionType type, String prompt, String options, String answer) {
        this.quiz = quiz;
        this.position = position;
        this.type = type;
        this.prompt = prompt;
        this.options = options;
        this.answer = answer;
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public int getPosition() { return position; }
    public QuestionType getType() { return type; }
    public String getPrompt() { return prompt; }
    public String getOptions() { return options; }
    public String getAnswer() { return answer; }
}
