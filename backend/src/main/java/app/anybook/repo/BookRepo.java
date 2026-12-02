package app.anybook.repo;

import app.anybook.model.Book;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepo extends JpaRepository<Book, Long> {
    List<Book> findByOwnerEmailOrderByLastReadAtDescCreatedAtDesc(String ownerEmail);
    Optional<Book> findByIdAndOwnerEmail(Long id, String ownerEmail);
}
