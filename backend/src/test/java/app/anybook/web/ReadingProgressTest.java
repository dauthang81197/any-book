package app.anybook.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.anybook.model.Book;
import app.anybook.model.Book.Status;
import app.anybook.model.ReadingLog;
import app.anybook.repo.BookRepo;
import app.anybook.repo.ReadingLogRepo;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OidcLoginRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ReadingProgressTest {
    static final String OWNER = "owner@example.com";
    static final String OTHER = "other@example.com";

    @Autowired MockMvc mvc;
    @Autowired BookRepo books;
    @Autowired ReadingLogRepo logs;
    @MockitoBean R2Service r2;

    @BeforeEach
    void clean() {
        logs.deleteAll();
        books.deleteAll();
    }

    private static OidcLoginRequestPostProcessor as(String email) {
        return oidcLogin().idToken(t -> t.claim("email", email));
    }

    private Book seed(String owner, int totalPages) {
        Book b = new Book();
        b.ownerEmail = owner;
        b.title = "T";
        b.objectKey = "books/" + UUID.randomUUID() + ".pdf";
        b.totalPages = totalPages;
        return books.save(b);
    }

    private void save(Book b, String owner, int page, int total, long seconds) throws Exception {
        mvc.perform(put("/api/books/" + b.id + "/progress").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"page\":" + page + ",\"totalPages\":" + total + ",\"seconds\":" + seconds + "}"))
                .andExpect(status().isOk());
    }

    private Book reload(Book b) { return books.findById(b.id).orElseThrow(); }

    private ReadingLog today(Book b) {
        return logs.findByBookIdAndReadOn(b.id, LocalDate.now()).orElseThrow();
    }

    @Test
    void bookResumesAtItsLastPage() throws Exception {
        Book b = seed(OWNER, 20);
        b.lastPage = 7;
        books.save(b);
        mvc.perform(get("/api/books/" + b.id).with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastPage").value(7))
                .andExpect(jsonPath("$.totalPages").value(20));
    }

    @Test
    void normalSaveUpdatesBookAndTodaysLog() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 5, 10, 30);
        Book after = reload(b);
        assertEquals(5, after.lastPage);
        assertEquals(30, after.totalSeconds);
        assertEquals(Status.READING, after.status);
        assertNotNull(after.lastReadAt);
        ReadingLog log = today(b);
        assertEquals(30, log.seconds);
        assertEquals(4, log.pagesRead); // from the stored page 1 to page 5
        assertEquals(OWNER, log.ownerEmail);
    }

    @Test
    void secondSaveTheSameDayGrowsTheSameLogRow() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 3, 10, 20);
        save(b, OWNER, 6, 10, 40);
        assertEquals(1, logs.count());
        ReadingLog log = today(b);
        assertEquals(60, log.seconds);
        assertEquals(5, log.pagesRead); // 1 -> 3 is 2, 3 -> 6 is 3
        assertEquals(60, reload(b).totalSeconds);
    }

    @Test
    void recordedTimeIsCappedPerSaveAndNeverNegative() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 2, 10, 99999);
        assertEquals(3600, reload(b).totalSeconds);
        save(b, OWNER, 3, 10, -50);
        assertEquals(3600, reload(b).totalSeconds);
        assertEquals(3600, today(b).seconds);
    }

    @Test
    void pageBeyondTheEndIsClampedAndFinishesTheBook() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 99, 10, 5);
        Book after = reload(b);
        assertEquals(10, after.lastPage);
        assertEquals(Status.FINISHED, after.status);
    }

    @Test
    void pageBelowTheStartIsClampedToOne() throws Exception {
        Book b = seed(OWNER, 10);
        b.lastPage = 5;
        books.save(b);
        save(b, OWNER, 0, 10, 5);
        assertEquals(1, reload(b).lastPage);
        save(b, OWNER, -4, 10, 5);
        assertEquals(1, reload(b).lastPage);
        assertEquals(0, today(b).pagesRead); // going back never counts as pages read
    }

    @Test
    void reachingTheLastPageFinishesAndEarlierPagesKeepReading() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 9, 10, 5);
        assertEquals(Status.READING, reload(b).status);
        save(b, OWNER, 10, 10, 5);
        assertEquals(Status.FINISHED, reload(b).status);
    }

    @Test
    void unknownTotalInTheRequestFallsBackToTheStoredTotal() throws Exception {
        Book b = seed(OWNER, 10);
        save(b, OWNER, 99, 0, 5);
        Book after = reload(b);
        assertEquals(10, after.totalPages);
        assertEquals(10, after.lastPage);
        assertEquals(Status.FINISHED, after.status);
    }

    @Test
    void anotherOwnersBookReturns404AndIsUnchanged() throws Exception {
        Book theirs = seed(OTHER, 10);
        mvc.perform(put("/api/books/" + theirs.id + "/progress").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"page\":5,\"totalPages\":10,\"seconds\":30}"))
                .andExpect(status().isNotFound());
        Book after = reload(theirs);
        assertEquals(1, after.lastPage);
        assertEquals(0, after.totalSeconds);
        assertEquals(Status.NOT_STARTED, after.status);
        assertTrue(logs.findAll().isEmpty());
    }
}
