package dev.gdinizds.discordsearchbot.domain.service;

import dev.gdinizds.discordsearchbot.domain.model.HitItem;
import dev.gdinizds.discordsearchbot.domain.model.SearchSession;
import dev.gdinizds.discordsearchbot.domain.model.SearchType;
import dev.gdinizds.discordsearchbot.support.ComponentTree;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SearchLayoutBuilderTest {

    private final SearchLayoutBuilder layoutBuilder = new SearchLayoutBuilder();

    @Test
    void rendersWebSearchResultWithButtons() {
        List<HitItem> items = List.of(
                new HitItem("Spring Boot Docs", "https://spring.io", "Official docs for Spring", null, null, "google", null, SearchType.WEB),
                new HitItem("Spring Boot Tutorial", "https://baeldung.com", "Tutorial for Spring", null, null, "bing", null, SearchType.WEB)
        );

        SearchSession session = SearchSession.create(
                "sess-123", "corr-123", "u1", "g1", "ch1", "m1", "tok1", "spring boot", SearchType.WEB, items, Instant.now(), 3600
        );

        var rendered = layoutBuilder.render(session, "guilherme");

        assertThat(rendered.components()).hasSize(1);
        Map<String, Object> container = rendered.components().get(0);
        assertThat(container.get("type")).isEqualTo(17);
        assertThat(container.get("accent_color")).isEqualTo(0x5865F2);

        String text = ComponentTree.text(rendered.components());
        assertThat(text).contains("### [Spring Boot Docs](https://spring.io)");
        assertThat(text).contains("Official docs for Spring");
        assertThat(text).contains("📑 **Categoria:** Web · 🔍 **Motor:** GOOGLE · 📊 **Posição:** 1 de 2");
        assertThat(text).contains("-# SearXNG • Solicitado por @guilherme");

        List<Map<?, ?>> buttons = ComponentTree.buttons(rendered.components());
        assertThat(buttons).hasSize(4);
        assertThat(buttons).allSatisfy(b -> assertThat(b.get("style")).isInstanceOf(Integer.class));

        Map<?, ?> prevBtn = (Map<?, ?>) buttons.get(0);
        assertThat(prevBtn.get("custom_id")).isEqualTo("search:prev:sess-123");
        assertThat(prevBtn.get("label")).isEqualTo("◀ Anterior");
        assertThat(prevBtn.get("disabled")).isEqualTo(true);

        Map<?, ?> randBtn = (Map<?, ?>) buttons.get(1);
        assertThat(randBtn.get("custom_id")).isEqualTo("search:rand:sess-123");
        assertThat(randBtn.get("label")).isEqualTo("🎲 Aleatório");
        assertThat(randBtn.get("disabled")).isEqualTo(false);

        Map<?, ?> nextBtn = (Map<?, ?>) buttons.get(2);
        assertThat(nextBtn.get("custom_id")).isEqualTo("search:next:sess-123");
        assertThat(nextBtn.get("label")).isEqualTo("Próximo ▶");
        assertThat(nextBtn.get("disabled")).isEqualTo(false);

        Map<?, ?> linkBtn = (Map<?, ?>) buttons.get(3);
        assertThat(linkBtn.get("url")).isEqualTo("https://spring.io");
        assertThat(linkBtn.get("style")).isEqualTo(5);
    }

    @Test
    void rendersThumbnailAsSectionAccessory() {
        List<HitItem> items = List.of(
                new HitItem("News [ao vivo]", "https://news.example.com/a", "Resumo", "https://news.example.com/a.jpg", null, "bing", null, SearchType.NEWS)
        );
        SearchSession session = SearchSession.create(
                "sess-news", "corr-news", "u1", "g1", "ch1", "m1", "tok1", "news", SearchType.NEWS, items, Instant.now(), 3600
        );

        var rendered = layoutBuilder.render(session, null);

        assertThat(ComponentTree.ofType(rendered.components(), 9)).hasSize(1);
        assertThat(ComponentTree.ofType(rendered.components(), 11))
                .singleElement()
                .satisfies(t -> assertThat(t.get("media")).isEqualTo(Map.of("url", "https://news.example.com/a.jpg")));
        assertThat(ComponentTree.text(rendered.components())).contains("### [News \\[ao vivo\\]](https://news.example.com/a)");
        assertThat(ComponentTree.text(rendered.components())).contains("-# SearXNG • Termo: news");
    }

    @Test
    void rendersImageSearchWithInternalS3MediaUrl() {
        List<HitItem> items = List.of(
                new HitItem("Cat Picture", "https://origin.com/cat.html", "Cute cat", "https://origin.com/cat.jpg", "http://garage.garage.svc.cluster.local:3900/bucket/cat.jpg", "qwant", "1920x1080", SearchType.IMAGE)
        );

        SearchSession session = SearchSession.create(
                "sess-img", "corr-img", "u1", "g1", "ch1", "m1", "tok1", "cat", SearchType.IMAGE, items, Instant.now(), 3600
        );

        var rendered = layoutBuilder.render(session, "guilherme");
        assertThat(galleryUrl(rendered)).isEqualTo("attachment://cat.jpg");
        assertThat(rendered.attachments()).hasSize(1);
        assertThat(rendered.attachments().get(0).url()).isEqualTo("http://garage.garage.svc.cluster.local:3900/bucket/cat.jpg");
        assertThat(rendered.attachments().get(0).name()).isEqualTo("cat.jpg");
    }

    @Test
    void rendersImageSearchWithExternalMediaUrl() {
        List<HitItem> items = List.of(
                new HitItem("Dog Picture", "https://origin.com/dog.html", "Cute dog", "https://cdn.example.com/dog.jpg", "https://cdn.example.com/dog.jpg", "google", "1920x1080", SearchType.IMAGE)
        );

        SearchSession session = SearchSession.create(
                "sess-dog", "corr-dog", "u1", "g1", "ch1", "m1", "tok1", "dog", SearchType.IMAGE, items, Instant.now(), 3600
        );

        var rendered = layoutBuilder.render(session, "guilherme");
        assertThat(galleryUrl(rendered)).isEqualTo("https://cdn.example.com/dog.jpg");
        assertThat(rendered.attachments()).isEmpty();
    }

    @Test
    void rendersEmptyAndErrorMessages() {
        var empty = layoutBuilder.renderEmpty("nothing", SearchType.WEB);
        assertThat(empty.components()).hasSize(1);
        assertThat(ComponentTree.text(empty.components())).contains("### 🔍 Nenhum resultado encontrado");

        var error = layoutBuilder.renderError("Timeout connecting to search engine");
        assertThat(ComponentTree.text(error.components())).contains("### ⚠️ Falha ao executar pesquisa");
    }

    private static Object galleryUrl(SearchLayoutBuilder.RenderedMessage rendered) {
        Map<?, ?> gallery = ComponentTree.ofType(rendered.components(), 12).getFirst();
        Map<?, ?> item = (Map<?, ?>) ((List<?>) gallery.get("items")).getFirst();
        return ((Map<?, ?>) item.get("media")).get("url");
    }
}
