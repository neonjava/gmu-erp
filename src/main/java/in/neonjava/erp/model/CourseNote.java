package in.neonjava.erp.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** A PDF of notes a faculty member uploaded for a course. The file itself is kept in the database. */
@Entity
@Table(name = "course_notes")
public class CourseNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "course_id")
    private Course course;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private String fileName;

    private long size;

    private LocalDateTime uploadedAt = LocalDateTime.now();

    /** Up to 10 MB. The explicit length makes MySQL use MEDIUMBLOB (16 MB); without it the column is far too small. */
    @Lob
    @Column(nullable = false, length = 16_000_000)
    private byte[] data;

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public byte[] getData() { return data; }
    public void setData(byte[] data) { this.data = data; }
}
