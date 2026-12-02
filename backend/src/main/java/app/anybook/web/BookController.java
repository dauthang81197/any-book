package app.anybook.web;

import app.anybook.model.Book;
import app.anybook.model.Book.Status;
import app.anybook.model.ReadingLog;
import app.anybook.repo.BookRepo;
import app.anybook.repo.ReadingLogRepo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class BookController {
    private final BookRepo books;
    private final ReadingLogRepo logs;
    private final R2Service r2;
    private final TranslateService translator;

    public BookController(BookRepo books, ReadingLogRepo logs, R2Service r2, TranslateService translator) {
        this.books = books; this.logs = logs; this.r2 = r2; this.translator = translator;
    }

    record UploadReq(@NotBlank String fileName) {}
    record RegisterReq(@NotBlank String title, @NotBlank String objectKey, String fileName, int totalPages,
                       @Size(max = 60) String topic) {}
    record ProgressReq(int page, int totalPages, long seconds) {}
    record StatusReq(Status status) {}
    record NotesReq(@Size(max = 20000) String notes) {}
    record TitleReq(@NotBlank @Size(max = 255) String title) {}
    record TopicReq(@Size(max = 60) String topic) {}
    record TranslateReq(@NotBlank @Size(max = 1000) String text) {}

    private static String email(OidcUser u) { return u.getEmail().toLowerCase(); }

    private Book own(Long id, OidcUser u) {
        return books.findByIdAndOwnerEmail(id, email(u))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/me")
    public Map<String, Object> me(@AuthenticationPrincipal OidcUser u) {
        if (u == null) return Map.of("authenticated", false);
        return Map.of("authenticated", true, "email", u.getEmail(), "name", String.valueOf(u.getFullName()));
    }

    @GetMapping("/books")
    public List<Book> list(@AuthenticationPrincipal OidcUser u) {
        return books.findByOwnerEmailOrderByLastReadAtDescCreatedAtDesc(email(u));
    }

    @PostMapping("/books/upload-url")
    public Map<String, String> uploadUrl(@Valid @RequestBody UploadReq req) {
        String key = "books/" + UUID.randomUUID() + ".pdf";
        return Map.of("objectKey", key, "url", r2.signedPut(key));
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public Book register(@Valid @RequestBody RegisterReq req, @AuthenticationPrincipal OidcUser u) {
        if (!req.objectKey().startsWith("books/") || !req.objectKey().endsWith(".pdf"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad object key");
        Long size = r2.sizeOrNull(req.objectKey());
        if (size == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file not uploaded");
        Book b = new Book();
        b.ownerEmail = email(u);
        b.title = req.title();
        b.fileName = req.fileName();
        b.objectKey = req.objectKey();
        b.sizeBytes = size;
        b.totalPages = req.totalPages();
        String t = req.topic() == null ? "" : req.topic().trim();
        b.topic = t.isEmpty() ? null : t;
        return books.save(b);
    }

    @GetMapping("/books/{id}/file-url")
    public Map<String, String> fileUrl(@PathVariable Long id, @AuthenticationPrincipal OidcUser u) {
        return Map.of("url", r2.signedGet(own(id, u).objectKey));
    }

    @GetMapping("/books/{id}")
    public Book get(@PathVariable Long id, @AuthenticationPrincipal OidcUser u) { return own(id, u); }

    @PutMapping("/books/{id}/progress")
    @Transactional
    public Book progress(@PathVariable Long id, @RequestBody ProgressReq req, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        int page = Math.max(1, req.page());
        int total = req.totalPages() > 0 ? req.totalPages() : b.totalPages;
        long secs = Math.max(0, Math.min(req.seconds(), 3600));
        int delta = Math.max(0, page - b.lastPage);
        b.totalPages = total;
        b.lastPage = total > 0 ? Math.min(page, total) : page;
        b.totalSeconds += secs;
        b.lastReadAt = Instant.now();
        if (b.status != Status.FINISHED || b.lastPage < total) {
            b.status = (total > 0 && b.lastPage >= total) ? Status.FINISHED : Status.READING;
        }
        LocalDate today = LocalDate.now();
        ReadingLog log = logs.findByBookIdAndReadOn(id, today).orElseGet(() -> {
            ReadingLog l = new ReadingLog();
            l.bookId = id; l.ownerEmail = b.ownerEmail; l.readOn = today;
            return l;
        });
        log.seconds += secs;
        log.pagesRead += delta;
        logs.save(log);
        return books.save(b);
    }

    /** Lets the user mark a book finished (or not started) so it becomes deletable. */
    @PutMapping("/books/{id}/status")
    public Book status(@PathVariable Long id, @RequestBody StatusReq req, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        b.status = req.status();
        return books.save(b);
    }

    @PutMapping("/books/{id}/notes")
    public Book notes(@PathVariable Long id, @Valid @RequestBody NotesReq req, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        b.notes = req.notes() == null ? "" : req.notes();
        return books.save(b);
    }

    /** Renames the book; the stored file and its object key are untouched. */
    @PutMapping("/books/{id}/title")
    public Book title(@PathVariable Long id, @Valid @RequestBody TitleReq req, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        String t = req.title().trim();
        if (t.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title is blank");
        b.title = t;
        return books.save(b);
    }

    /** Sets or clears (blank) the book's topic; surrounding spaces are trimmed. */
    @PutMapping("/books/{id}/topic")
    public Book topic(@PathVariable Long id, @Valid @RequestBody TopicReq req, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        String t = req.topic() == null ? "" : req.topic().trim();
        b.topic = t.isEmpty() ? null : t;
        return books.save(b);
    }

    @DeleteMapping("/books/{id}")
    @Transactional
    public void delete(@PathVariable Long id, @AuthenticationPrincipal OidcUser u) {
        Book b = own(id, u);
        if (b.status == Status.READING)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Book is being read; finish it or mark it first");
        r2.delete(b.objectKey);
        logs.deleteByBookId(id);
        books.delete(b);
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(@AuthenticationPrincipal OidcUser u) {
        String e = email(u);
        List<Book> all = books.findByOwnerEmailOrderByLastReadAtDescCreatedAtDesc(e);
        LocalDate from = LocalDate.now().minusDays(29);
        List<ReadingLog> recent = logs.findByOwnerEmailAndReadOnGreaterThanEqualOrderByReadOn(e, from);
        return Map.of(
            "totalBooks", all.size(),
            "reading", all.stream().filter(b -> b.status == Status.READING).count(),
            "finished", all.stream().filter(b -> b.status == Status.FINISHED).count(),
            "totalSeconds", all.stream().mapToLong(b -> b.totalSeconds).sum(),
            "daily", recent.stream().map(l -> Map.of("day", l.readOn.toString(), "seconds", l.seconds,
                    "pages", l.pagesRead)).toList());
    }

    @PostMapping("/translate")
    public Map<String, String> translate(@Valid @RequestBody TranslateReq req) {
        try {
            return Map.of("translation", translator.translate(req.text().trim()));
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "translation failed");
        }
    }
}
