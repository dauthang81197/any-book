package app.anybook.web;

import app.anybook.config.AppProps;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class TranslateService {
    private final AppProps props;
    private final RestClient http;

    public TranslateService(AppProps props, RestClient.Builder http) {
        this.props = props;
        this.http = http.build();
    }

    public String translate(String text) {
        String key = props.translate().googleApiKey();
        String target = props.translate().target();
        if (key != null && !key.isBlank()) {
            JsonNode r = http.post()
                    .uri("https://translation.googleapis.com/language/translate/v2?key={k}", key)
                    .body(Map.of("q", List.of(text), "target", target, "format", "text"))
                    .retrieve().body(JsonNode.class);
            return nonBlank(r.at("/data/translations/0/translatedText").asText(""));
        }
        // Free fallback: MyMemory (no key, ~500 chars per request, daily quota)
        var uri = UriComponentsBuilder.fromUriString("https://api.mymemory.translated.net/get")
                .queryParam("q", text).queryParam("langpair", "Autodetect|" + target).build().encode().toUri();
        JsonNode r = http.get().uri(uri).retrieve().body(JsonNode.class);
        // MyMemory reports quota and length problems as normal answers: a status other than 200 or a warning text
        String translated = r.at("/responseData/translatedText").asText("");
        if (!"200".equals(r.path("responseStatus").asText("200")) || translated.startsWith("MYMEMORY WARNING")) {
            throw new IllegalStateException("translation provider refused the request");
        }
        return nonBlank(translated);
    }

    private static String nonBlank(String text) {
        if (text.isBlank()) throw new IllegalStateException("translation provider returned no text");
        return text;
    }
}
