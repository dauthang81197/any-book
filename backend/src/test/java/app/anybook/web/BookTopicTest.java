package app.anybook.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class BookTopicTest {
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

    @Test
    void newBookHasNoTopic() throws Exception {
        Book b = seed(OWNER);
        mvc.perform(get("/api/books/" + b.id).with(as(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic").doesNotExist());
    }

    @Test
    void topicIsSavedTrimmedAndListed() throws Exception {
        Book b = seed(OWNER);
        mvc.perform(put("/api/books/" + b.id + "/topic").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"  Lập trình \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic").value("Lập trình"));
        assertEquals("Lập trình", books.findById(b.id).orElseThrow().topic);
        mvc.perform(get("/api/books").with(as(OWNER))).andExpect(jsonPath("$[0].topic").value("Lập trình"));
    }

    @Test
    void blankOrMissingTopicClearsIt() throws Exception {
        Book b = seed(OWNER);
        setTopic(b, OWNER, "{\"topic\":\"Kinh tế\"}");
        setTopic(b, OWNER, "{\"topic\":\"   \"}");
        assertNull(books.findById(b.id).orElseThrow().topic);
        setTopic(b, OWNER, "{\"topic\":\"Kinh tế\"}");
        setTopic(b, OWNER, "{}");
        assertNull(books.findById(b.id).orElseThrow().topic);
    }

    @Test
    void topicOver60CharactersIsRejectedAndNothingChanges() throws Exception {
        Book b = seed(OWNER);
        mvc.perform(put("/api/books/" + b.id + "/topic").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"" + "x".repeat(61) + "\"}"))
                .andExpect(status().isBadRequest());
        assertNull(books.findById(b.id).orElseThrow().topic);
    }

    @Test
    void anotherOwnersBookIsNotFoundAndUnchanged() throws Exception {
        Book theirs = seed(OTHER);
        mvc.perform(put("/api/books/" + theirs.id + "/topic").with(as(OWNER)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"Hack\"}"))
                .andExpect(status().isNotFound());
        assertNull(books.findById(theirs.id).orElseThrow().topic);
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        Book b = seed(OWNER);
        mvc.perform(put("/api/books/" + b.id + "/topic").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }
}
