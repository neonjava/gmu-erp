package in.neonjava.erp.service;

import in.neonjava.erp.model.Course;
import in.neonjava.erp.model.CourseNote;
import in.neonjava.erp.repo.CourseNoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;

/** PDF notes that faculty upload for a course and students read. */
@Service
public class NoteService {

    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private final CourseNoteRepository notes;

    public NoteService(CourseNoteRepository notes) {
        this.notes = notes;
    }

    @Transactional
    public CourseNote upload(Course course, String title, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a PDF file to upload");
        if (file.getSize() > MAX_BYTES) throw new IllegalArgumentException("That file is larger than 10 MB");
        String name = file.getOriginalFilename() == null ? "notes.pdf" : file.getOriginalFilename().replaceAll("[\\\\/]", "_");
        if (!name.toLowerCase().endsWith(".pdf")) throw new IllegalArgumentException("Only PDF files can be uploaded");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("The file could not be read, please try again");
        }
        // The extension is only a name: check the file really starts like a PDF.
        if (!looksLikePdf(bytes)) throw new IllegalArgumentException("That file is not a real PDF");

        String t = title == null ? "" : title.trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) t = name.substring(0, name.length() - 4);
        if (t.length() > 200) throw new IllegalArgumentException("The title is too long (200 characters at most)");

        CourseNote n = new CourseNote();
        n.setCourse(course);
        n.setTitle(t);
        n.setFileName(name.length() > 250 ? name.substring(name.length() - 250) : name);
        n.setSize(bytes.length);
        n.setData(bytes);
        return notes.save(n);
    }

    static boolean looksLikePdf(byte[] b) {
        // Readers allow a little junk before the header, so look in the first 1 KB.
        String head = new String(b, 0, Math.min(b.length, 1024), java.nio.charset.StandardCharsets.ISO_8859_1);
        return head.contains("%PDF-");
    }

    public CourseNote get(Long id) {
        return notes.findById(id).orElseThrow(() -> new NoSuchElementException("Note not found"));
    }

    public List<CourseNoteRepository.Info> infoFor(Collection<Course> courses) {
        return courses.isEmpty() ? List.of() : notes.infoFor(courses);
    }

    @Transactional
    public void delete(CourseNote n) {
        notes.delete(n);
    }
}
