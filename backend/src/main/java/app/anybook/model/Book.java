package app.anybook.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Book {
    public enum Status { NOT_STARTED, READING, FINISHED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false) public String ownerEmail;
    @Column(nullable = false) public String title;
    public String fileName;
    @Column(nullable = false, unique = true) public String objectKey;
    public long sizeBytes;
    public int totalPages;
    public int lastPage = 1;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Status status = Status.NOT_STARTED;
    @Column(length = 20000) public String notes = "";
    /** Optional single topic used to filter the library; null = uncategorised. */
    @Column(length = 60) public String topic;
    public Instant createdAt = Instant.now();
    public Instant lastReadAt;
    public long totalSeconds;
}
