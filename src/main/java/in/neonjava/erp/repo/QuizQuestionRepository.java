package in.neonjava.erp.repo;

import in.neonjava.erp.model.Quiz;
import in.neonjava.erp.model.QuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, Long> {
    List<QuizQuestion> findByQuizOrderByPosition(Quiz quiz);
    void deleteByQuiz(Quiz quiz);
}
