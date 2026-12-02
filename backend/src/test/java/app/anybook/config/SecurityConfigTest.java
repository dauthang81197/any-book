package app.anybook.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {
    @Autowired MockMvc mvc;

    private static AppProps withAllowed(String allowed) {
        return new AppProps("http://localhost:5173", allowed, null, null);
    }

    @Test
    void allowedEmailMatchesIgnoringCaseAndWhitespace() {
        AppProps p = withAllowed(" Owner@Example.com , second@example.com ");
        assertTrue(SecurityConfig.isAllowed("owner@example.com", p));
        assertTrue(SecurityConfig.isAllowed("OWNER@EXAMPLE.COM", p));
        assertTrue(SecurityConfig.isAllowed("second@example.com", p));
    }

    @Test
    void unlistedNullAndEmptyListAreRefused() {
        assertFalse(SecurityConfig.isAllowed("stranger@example.com", withAllowed("owner@example.com")));
        assertFalse(SecurityConfig.isAllowed(null, withAllowed("owner@example.com")));
        assertFalse(SecurityConfig.isAllowed("owner@example.com", withAllowed("")));
        assertFalse(SecurityConfig.isAllowed("owner@example.com", withAllowed(null)));
    }

    @Test
    void anonymousApiCallsAreUnauthorized() throws Exception {
        mvc.perform(get("/api/books")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/translate").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meIsPublicAndReportsAnonymous() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));
    }

    @Test
    void meReportsSignedInOwner() throws Exception {
        mvc.perform(get("/api/me").with(oidcLogin().idToken(t -> t.claim("email", "owner@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.email").value("owner@example.com"));
    }

    @Test
    void logoutReturns204AndEndsTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        var login = oidcLogin().idToken(t -> t.claim("email", "owner@example.com"));
        // signed in: the same session is recognised before logout
        mvc.perform(get("/api/me").session(session).with(login)).andExpect(jsonPath("$.authenticated").value(true));
        mvc.perform(post("/api/logout").session(session).with(login)).andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
        // after logout the old session is anonymous again
        mvc.perform(get("/api/me").session(session)).andExpect(jsonPath("$.authenticated").value(false));
        mvc.perform(get("/api/books").session(session)).andExpect(status().isUnauthorized());
    }

    /** A failed Google callback must land on the app with a flag, not on Spring's default login page. */
    @Test
    void failedLoginRedirectsToTheAppWithAFlag() throws Exception {
        mvc.perform(get("/login/oauth2/code/google").param("error", "access_denied").param("state", "x"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost:5173/?login_error=1"));
    }
}
