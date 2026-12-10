package in.neonjava.erp.repo;

import in.neonjava.erp.model.Quiz;
import in.neonjava.erp.model.QuizAttempt;
import in.neonjava.erp.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {
    Optional<QuizAttempt> findByQuizAndStudent(Quiz quiz, Student student);
    List<QuizAttempt> findByStudent(Student student);
    void deleteByStudent(Student student);
    List<QuizAttempt> findByQuizOrderByStudentUsn(Quiz quiz);
    List<QuizAttempt> findByQuizIn(Collection<Quiz> quizzes);
    void deleteByQuiz(Quiz quiz);
}
