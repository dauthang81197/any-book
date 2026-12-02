package app.anybook.web;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TranslateEndpointTest {
    @Autowired MockMvc mvc;
    @MockitoBean TranslateService translator;
    @MockitoBean R2Service r2;

    private org.springframework.test.web.servlet.ResultActions translate(String text) throws Exception {
        return mvc.perform(post("/api/translate")
                .with(oidcLogin().idToken(t -> t.claim("email", "owner@example.com")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"" + text + "\"}"));
    }

    @Test
    void successReturnsTheTranslation() throws Exception {
        when(translator.translate("Hello")).thenReturn("Xin chào");
        translate("Hello").andExpect(status().isOk()).andExpect(jsonPath("$.translation").value("Xin chào"));
    }

    @Test
    void providerFailureIsABadGateway() throws Exception {
        when(translator.translate(anyString())).thenThrow(new IllegalStateException("provider refused"));
        translate("Hello").andExpect(status().isBadGateway());
    }

    @Test
    void blankTextIsRejectedBeforeCallingTheProvider() throws Exception {
        translate("   ").andExpect(status().isBadRequest());
        verify(translator, never()).translate(anyString());
    }

    @Test
    void textOver1000CharactersIsRejected() throws Exception {
        translate("a".repeat(1001)).andExpect(status().isBadRequest());
        verify(translator, never()).translate(anyString());
    }

    @Test
    void textOfExactly1000CharactersIsAccepted() throws Exception {
        String text = "a".repeat(1000);
        when(translator.translate(text)).thenReturn("ok");
        translate(text).andExpect(status().isOk());
    }
}
