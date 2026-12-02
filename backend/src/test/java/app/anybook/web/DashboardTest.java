package app.anybook.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OidcLoginRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardTest {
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

    private Book book(String owner, Status status, long seconds) {
        Book b = new Book();
        b.ownerEmail = owner;
        b.title = "T";
        b.objectKey = "books/" + UUID.randomUUID() + ".pdf";
        b.status = status;
        b.totalPages = 10;
        b.totalSeconds = seconds;
        return books.save(b);
    }

    private void log(Book b, LocalDate day, long seconds, int pages) {
        ReadingLog l = new ReadingLog();
        l.bookId = b.id;
        l.ownerEmail = b.ownerEmail;
        l.readOn = day;
        l.seconds = seconds;
        l.pagesRead = pages;
        logs.save(l);
    }

    @Test
    void countsMatchTheLibrary() throws Exception {
        book(OWNER, Status.READING, 0);
        book(OWNER, Status.FINISHED, 0);
        book(OWNER, Status.NOT_STARTED, 0);
        mvc.perform(get("/api/dashboard").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBooks").value(3))
                .andExpect(jsonPath("$.reading").value(1))
                .andExpect(jsonPath("$.finished").value(1));
    }

    @Test
    void totalTimeSumsBooksAndDailyRowsCarryTimeAndPages() throws Exception {
        Book a = book(OWNER, Status.READING, 60);
        Book b = book(OWNER, Status.FINISHED, 120);
        LocalDate today = LocalDate.now();
        log(a, today, 60, 3);
        log(b, today.minusDays(1), 120, 7);
        mvc.perform(get("/api/dashboard").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSeconds").value(180))
                .andExpect(jsonPath("$.daily.length()").value(2))
                .andExpect(jsonPath("$.daily[0].day").value(today.minusDays(1).toString()))
                .andExpect(jsonPath("$.daily[0].seconds").value(120))
                .andExpect(jsonPath("$.daily[0].pages").value(7))
                .andExpect(jsonPath("$.daily[1].day").value(today.toString()))
                .andExpect(jsonPath("$.daily[1].seconds").value(60))
                .andExpect(jsonPath("$.daily[1].pages").value(3));
    }

    @Test
    void thirtyDayWindowIncludesDay29AndExcludesDay30() throws Exception {
        Book b = book(OWNER, Status.READING, 90);
        LocalDate today = LocalDate.now();
        log(b, today.minusDays(29), 30, 1);
        log(b, today.minusDays(30), 60, 2);
        mvc.perform(get("/api/dashboard").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daily.length()").value(1))
                .andExpect(jsonPath("$.daily[0].day").value(today.minusDays(29).toString()));
    }

    @Test
    void eachOwnerSeesOnlyTheirOwnNumbers() throws Exception {
        Book mine = book(OWNER, Status.READING, 50);
        Book theirs = book(OTHER, Status.FINISHED, 500);
        book(OTHER, Status.FINISHED, 500);
        log(mine, LocalDate.now(), 50, 2);
        log(theirs, LocalDate.now(), 500, 9);
        mvc.perform(get("/api/dashboard").with(as(OWNER)))
                .andExpect(jsonPath("$.totalBooks").value(1))
                .andExpect(jsonPath("$.finished").value(0))
                .andExpect(jsonPath("$.totalSeconds").value(50))
                .andExpect(jsonPath("$.daily.length()").value(1))
                .andExpect(jsonPath("$.daily[0].pages").value(2));
        mvc.perform(get("/api/dashboard").with(as(OTHER)))
                .andExpect(jsonPath("$.totalBooks").value(2))
                .andExpect(jsonPath("$.totalSeconds").value(1000));
    }

    @Test
    void emptyLibraryGivesZerosAndNoDailyRows() throws Exception {
        mvc.perform(get("/api/dashboard").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBooks").value(0))
                .andExpect(jsonPath("$.reading").value(0))
                .andExpect(jsonPath("$.finished").value(0))
                .andExpect(jsonPath("$.totalSeconds").value(0))
                .andExpect(jsonPath("$.daily.length()").value(0));
    }
}
