package app.anybook.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import app.anybook.config.AppProps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TranslateServiceTest {
    RestClient.Builder builder;
    MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private TranslateService service(String googleKey) {
        return new TranslateService(
                new AppProps("http://localhost:5173", "", null, new AppProps.Translate(googleKey, "vi")), builder);
    }

    private void freeAnswers(String json) {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://api.mymemory.translated.net/get")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(requestTo(org.hamcrest.Matchers.containsString("langpair=Autodetect%7Cvi")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    void freeProviderTranslation() {
        freeAnswers("{\"responseData\":{\"translatedText\":\"Xin chào\"},\"responseStatus\":200}");
        assertEquals("Xin chào", service("").translate("Hello"));
        server.verify();
    }

    @Test
    void freeProviderWithStringStatus200IsAccepted() {
        freeAnswers("{\"responseData\":{\"translatedText\":\"Xin chào\"},\"responseStatus\":\"200\"}");
        assertEquals("Xin chào", service(null).translate("Hello"));
    }

    @Test
    void keyedProviderUsesTheGoogleEndpoint() {
        server.expect(requestTo("https://translation.googleapis.com/language/translate/v2?key=secret"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"data\":{\"translations\":[{\"translatedText\":\"Xin chào\"}]}}",
                        MediaType.APPLICATION_JSON));
        assertEquals("Xin chào", service("secret").translate("Hello"));
        server.verify();
    }

    @Test
    void quotaWarningIsAFailureNotATranslation() {
        freeAnswers("{\"responseData\":{\"translatedText\":\"MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE "
                + "TRANSLATIONS FOR TODAY.\"},\"responseStatus\":200}");
        assertThrows(IllegalStateException.class, () -> service("").translate("Hello"));
    }

    @Test
    void nonSuccessStatusIsAFailure() {
        freeAnswers("{\"responseData\":{\"translatedText\":\"QUERY LENGTH LIMIT EXCEEDED. MAX ALLOWED QUERY : 500 "
                + "CHARS\"},\"responseStatus\":\"403\"}");
        assertThrows(IllegalStateException.class, () -> service("").translate("Hello"));
    }

    @Test
    void blankTextIsAFailureOnBothPaths() {
        freeAnswers("{\"responseData\":{\"translatedText\":\"  \"},\"responseStatus\":200}");
        assertThrows(IllegalStateException.class, () -> service("").translate("Hello"));

        server.reset();
        server.expect(requestTo("https://translation.googleapis.com/language/translate/v2?key=secret"))
                .andRespond(withSuccess("{\"data\":{\"translations\":[{\"translatedText\":\"\"}]}}",
                        MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class, () -> service("secret").translate("Hello"));
    }

    @Test
    void providerErrorPropagates() {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://api.mymemory.translated.net/get")))
                .andRespond(withServerError());
        assertThrows(RuntimeException.class, () -> service("").translate("Hello"));
    }
}
