package app.anybook.repo;

import app.anybook.model.ReadingLog;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReadingLogRepo extends JpaRepository<ReadingLog, Long> {
    Optional<ReadingLog> findByBookIdAndReadOn(Long bookId, LocalDate day);
    List<ReadingLog> findByOwnerEmailAndReadOnGreaterThanEqualOrderByReadOn(String ownerEmail, LocalDate from);
    void deleteByBookId(Long bookId);
}
