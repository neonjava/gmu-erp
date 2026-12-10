package in.neonjava.erp.repo;

import in.neonjava.erp.model.Course;
import in.neonjava.erp.model.CourseNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface CourseNoteRepository extends JpaRepository<CourseNote, Long> {

    /** A note without its file, so lists do not pull every PDF out of the database. */
    interface Info {
        Long getId();
        String getTitle();
        String getFileName();
        long getSize();
        LocalDateTime getUploadedAt();
        Long getCourseId();
    }

    @Query("select n.id as id, n.title as title, n.fileName as fileName, n.size as size, n.uploadedAt as uploadedAt, n.course.id as courseId "
         + "from CourseNote n where n.course in :courses order by n.uploadedAt desc")
    List<Info> infoFor(Collection<Course> courses);

    void deleteByCourse(Course course);
}
