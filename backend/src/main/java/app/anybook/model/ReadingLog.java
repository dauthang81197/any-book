package app.anybook.model;

import jakarta.persistence.*;
import java.time.LocalDate;

/** One row per book per day. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"bookId", "readOn"}))
public class ReadingLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public Long bookId;
    public String ownerEmail;
    public LocalDate readOn;
    public long seconds;
    public int pagesRead;
}
