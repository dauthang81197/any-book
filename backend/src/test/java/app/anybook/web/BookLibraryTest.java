package app.anybook.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class BookLibraryTest {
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

    private Book seed(String owner, Status status) {
        Book b = new Book();
        b.ownerEmail = owner;
        b.title = "Book of " + owner;
        b.objectKey = "books/" + UUID.randomUUID() + ".pdf";
        b.status = status;
        b.totalPages = 10;
        return books.save(b);
    }

    private static String registerBody(String key) {
        return "{\"title\":\"T\",\"objectKey\":\"" + key + "\",\"fileName\":\"t.pdf\",\"totalPages\":3}";
    }

    @Test
    void registerUploadedPdfCreatesNotStartedBook() throws Exception {
        String key = "books/" + UUID.randomUUID() + ".pdf";
        when(r2.sizeOrNull(key)).thenReturn(1234L);
        mvc.perform(post("/api/books").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(key)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.totalPages").value(3));
        Book saved = books.findAll().get(0);
        assertEquals(OWNER, saved.ownerEmail);
        assertEquals(1234L, saved.sizeBytes);
    }

    @Test
    void registerCanSetATrimmedTopicAndRejectsOneOver60Characters() throws Exception {
        String key = "books/" + UUID.randomUUID() + ".pdf";
        when(r2.sizeOrNull(key)).thenReturn(123L);
        mvc.perform(post("/api/books").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"objectKey\":\"" + key + "\",\"totalPages\":3,\"topic\":\"  Lập trình \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.topic").value("Lập trình"));
        String key2 = "books/" + UUID.randomUUID() + ".pdf";
        when(r2.sizeOrNull(key2)).thenReturn(123L);
        mvc.perform(post("/api/books").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"T\",\"objectKey\":\"" + key2 + "\",\"totalPages\":3,\"topic\":\"" + "x".repeat(61) + "\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(1, books.count());
    }

    @Test
    void registerRejectsBadKeyAndSavesNothing() throws Exception {
        for (String key : new String[] {"other/x.pdf", "books/x.txt"}) {
            mvc.perform(post("/api/books").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody(key)))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(0, books.count());
    }

    @Test
    void registerRejectsObjectThatWasNeverUploaded() throws Exception {
        String key = "books/" + UUID.randomUUID() + ".pdf";
        when(r2.sizeOrNull(key)).thenReturn(null);
        mvc.perform(post("/api/books").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(key)))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void uploadUrlIsUnderBooksAndEndsWithPdf() throws Exception {
        when(r2.signedPut(anyString())).thenReturn("https://signed.example/put");
        mvc.perform(post("/api/books/upload-url").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fileName\":\"x.pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://signed.example/put"))
                .andExpect(jsonPath("$.objectKey").value(org.hamcrest.Matchers.matchesPattern("books/.+\\.pdf")));
    }

    @Test
    void eachOwnerSeesOnlyTheirOwnBooks() throws Exception {
        Book mine = seed(OWNER, Status.NOT_STARTED);
        seed(OTHER, Status.NOT_STARTED);
        mvc.perform(get("/api/books").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine.id));
    }

    @Test
    void anotherOwnersBookIsNotFoundForGetFileUrlStatusAndDelete() throws Exception {
        Book theirs = seed(OTHER, Status.FINISHED);
        mvc.perform(get("/api/books/" + theirs.id).with(as(OWNER))).andExpect(status().isNotFound());
        mvc.perform(get("/api/books/" + theirs.id + "/file-url").with(as(OWNER))).andExpect(status().isNotFound());
        mvc.perform(put("/api/books/" + theirs.id + "/status").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"READING\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/books/" + theirs.id).with(as(OWNER))).andExpect(status().isNotFound());
        assertTrue(books.existsById(theirs.id));
        assertEquals(Status.FINISHED, books.findById(theirs.id).orElseThrow().status);
        verify(r2, never()).delete(anyString());
    }

    @Test
    void readingBookCannotBeDeleted() throws Exception {
        Book b = seed(OWNER, Status.READING);
        mvc.perform(delete("/api/books/" + b.id).with(as(OWNER))).andExpect(status().isConflict());
        assertTrue(books.existsById(b.id));
        verify(r2, never()).delete(anyString());
    }

    @Test
    void notStartedAndFinishedBooksAreDeletedWithTheirFileAndLogs() throws Exception {
        for (Status s : new Status[] {Status.NOT_STARTED, Status.FINISHED}) {
            Book b = seed(OWNER, s);
            ReadingLog l = new ReadingLog();
            l.bookId = b.id; l.ownerEmail = OWNER; l.readOn = LocalDate.now(); l.seconds = 60; l.pagesRead = 2;
            logs.save(l);
            mvc.perform(delete("/api/books/" + b.id).with(as(OWNER))).andExpect(status().isOk());
            assertTrue(books.findById(b.id).isEmpty());
            assertTrue(logs.findAll().stream().noneMatch(x -> b.id.equals(x.bookId)));
            verify(r2).delete(b.objectKey);
        }
    }

    @Test
    void markingDoneUnlocksDeletion() throws Exception {
        Book b = seed(OWNER, Status.READING);
        mvc.perform(put("/api/books/" + b.id + "/status").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FINISHED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"));
        mvc.perform(delete("/api/books/" + b.id).with(as(OWNER))).andExpect(status().isOk());
        assertTrue(books.findById(b.id).isEmpty());
    }

    @Test
    void failedStorageDeleteKeepsTheBookAndItsLogs() throws Exception {
        Book b = seed(OWNER, Status.FINISHED);
        ReadingLog l = new ReadingLog();
        l.bookId = b.id; l.ownerEmail = OWNER; l.readOn = LocalDate.now();
        logs.save(l);
        doThrow(new RuntimeException("storage down")).when(r2).delete(b.objectKey);
        boolean failed;
        try {
            failed = mvc.perform(delete("/api/books/" + b.id).with(as(OWNER))).andReturn().getResponse().getStatus() >= 500;
        } catch (Exception thrown) {
            failed = true; // the container may surface the exception instead of a 500 response
        }
        assertTrue(failed, "a storage failure must surface as an error");
        verify(r2).delete(b.objectKey);
        assertTrue(books.existsById(b.id));
        assertEquals(1, logs.count());
    }

    @Test
    void fileUrlIsTheSignedUrlFromStorage() throws Exception {
        Book b = seed(OWNER, Status.NOT_STARTED);
        when(r2.signedGet(b.objectKey)).thenReturn("https://signed.example/get");
        mvc.perform(get("/api/books/" + b.id + "/file-url").with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://signed.example/get"));
    }
}
