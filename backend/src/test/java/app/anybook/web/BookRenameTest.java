package app.anybook.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.anybook.model.Book;
import app.anybook.model.Book.Status;
import app.anybook.repo.BookRepo;
import app.anybook.repo.ReadingLogRepo;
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
class BookRenameTest {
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

    private Book seed(String owner) {
        Book b = new Book();
        b.ownerEmail = owner;
        b.title = "Book";
        b.objectKey = "books/" + UUID.randomUUID() + ".pdf";
        b.status = Status.NOT_STARTED;
        b.totalPages = 10;
        return books.save(b);
    }

    private String setTopic(Book b, String owner, String json) throws Exception {
        return mvc.perform(put("/api/books/" + b.id + "/topic").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn().getResponse().getContentAsString();
    }

    private org.springframework.test.web.servlet.ResultActions rename(Book b, String owner, String json) throws Exception {
        return mvc.perform(put("/api/books/" + b.id + "/title").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void titleIsChangedAndTrimmedAndKeepsTheFile() throws Exception {
        Book b = seed(OWNER);
        String key = b.objectKey;
        rename(b, OWNER, "{\"title\":\"  Sách mới \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Sách mới"));
        Book saved = books.findById(b.id).orElseThrow();
        assertEquals("Sách mới", saved.title);
        assertEquals(key, saved.objectKey);
    }

    @Test
    void blankMissingOrOver255TitleIsRejectedAndNothingChanges() throws Exception {
        Book b = seed(OWNER);
        rename(b, OWNER, "{\"title\":\"   \"}").andExpect(status().isBadRequest());
        rename(b, OWNER, "{}").andExpect(status().isBadRequest());
        rename(b, OWNER, "{\"title\":\"" + "x".repeat(256) + "\"}").andExpect(status().isBadRequest());
        assertEquals("Book", books.findById(b.id).orElseThrow().title);
    }

    @Test
    void renamingIsAllowedWhileReading() throws Exception {
        Book b = seed(OWNER);
        b.status = Status.READING;
        books.save(b);
        rename(b, OWNER, "{\"title\":\"Renamed\"}").andExpect(status().isOk());
        assertEquals(Status.READING, books.findById(b.id).orElseThrow().status);
    }

    @Test
    void anotherOwnersBookIsNotFoundAndUnchanged() throws Exception {
        Book theirs = seed(OTHER);
        rename(theirs, OWNER, "{\"title\":\"Hack\"}").andExpect(status().isNotFound());
        assertEquals("Book", books.findById(theirs.id).orElseThrow().title);
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        Book b = seed(OWNER);
        mvc.perform(put("/api/books/" + b.id + "/title").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }
}
