package dev.gdinizds.discordsearchbot.domain.service;

import dev.gdinizds.discordsearchbot.domain.model.HitItem;
import dev.gdinizds.discordsearchbot.domain.model.OutboundResponse;
import dev.gdinizds.discordsearchbot.domain.model.SearchSession;
import dev.gdinizds.discordsearchbot.domain.model.SearchType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SearchLayoutBuilder {

    private static final int MAX_TITLE_LENGTH = 250;
    private static final int MAX_DESC_LENGTH = 2000;

    private static final int ACTION_ROW = 1;
    private static final int BUTTON = 2;
    private static final int SECTION = 9;
    private static final int TEXT_DISPLAY = 10;
    private static final int THUMBNAIL = 11;
    private static final int MEDIA_GALLERY = 12;
    private static final int SEPARATOR = 14;
    private static final int CONTAINER = 17;

    private static final int STYLE_PRIMARY = 1;
    private static final int STYLE_SECONDARY = 2;
    private static final int STYLE_LINK = 5;
    private static final int SPACING_SMALL = 1;

    private static final int COLOR_ERROR = 0xED4245;

    public record RenderedMessage(
            List<Map<String, Object>> components,
            List<OutboundResponse.Attachment> attachments
    ) {
    }

    public RenderedMessage render(SearchSession session, String requesterUsername) {
        HitItem item = session.currentItem();
        if (item == null) {
            return renderEmpty(session.query(), session.searchType());
        }

        List<Map<String, Object>> children = new ArrayList<>();
        List<OutboundResponse.Attachment> attachments = new ArrayList<>();

        String heading = "### " + formatTitleLink(item);
        String description = formatDescription(item);

        if (session.searchType() == SearchType.IMAGE) {
            children.add(text(heading));
            if (!description.isBlank()) children.add(text(description));
            String targetUrl = (item.mediaUrl() != null && !item.mediaUrl().isBlank())
                    ? item.mediaUrl()
                    : item.imageUrl();
            if (targetUrl != null && !targetUrl.isBlank()) {
                String mediaUrl = targetUrl;
                if (isInternalAttachment(targetUrl)) {
                    String filename = extractFilename(targetUrl);
                    attachments.add(new OutboundResponse.Attachment(targetUrl, filename, item.title()));
                    mediaUrl = "attachment://" + filename;
                }
                children.add(mediaGallery(mediaUrl, formatTitle(item.title())));
            }
        } else if (item.imageUrl() != null && item.imageUrl().startsWith("http")) {
            List<Map<String, Object>> sectionTexts = new ArrayList<>();
            sectionTexts.add(text(heading));
            if (!description.isBlank()) sectionTexts.add(text(description));
            children.add(Map.of(
                    "type", SECTION,
                    "components", sectionTexts,
                    "accessory", Map.of("type", THUMBNAIL, "media", Map.of("url", item.imageUrl()))
            ));
        } else {
            children.add(text(heading));
            if (!description.isBlank()) children.add(text(description));
        }

        children.add(separator(true));

        StringBuilder meta = new StringBuilder();
        meta.append("📑 **Categoria:** ").append(categoryLabel(session.searchType()));
        if (item.engine() != null && !item.engine().isBlank()) {
            meta.append(" · 🔍 **Motor:** ").append(item.engine().toUpperCase());
        }
        meta.append(" · 📊 **Posição:** ").append(session.currentIndex() + 1).append(" de ").append(session.totalResults());
        children.add(text(meta.toString()));

        String footerText = "-# SearXNG • " + (requesterUsername != null
                ? "Solicitado por @" + requesterUsername
                : "Termo: " + session.query());
        children.add(text(footerText));

        children.add(buildNavigationRow(session, item));

        return new RenderedMessage(List.of(container(colorForType(session.searchType()), children)), attachments);
    }

    public RenderedMessage renderEmpty(String query, SearchType type) {
        return card(COLOR_ERROR, "🔍 Nenhum resultado encontrado",
                "Não foram encontrados resultados para o termo **" + query + "** na categoria **" + categoryLabel(type) + "**.");
    }

    public RenderedMessage renderError(String errorMessage) {
        return card(COLOR_ERROR, "⚠️ Falha ao executar pesquisa",
                errorMessage != null && !errorMessage.isBlank() ? errorMessage : "Ocorreu um erro ao consultar o motor de busca.");
    }

    private static RenderedMessage card(int color, String title, String body) {
        return new RenderedMessage(List.of(container(color, List.of(text("### " + title), text(body)))), List.of());
    }

    private static Map<String, Object> container(int accentColor, List<Map<String, Object>> children) {
        return Map.of("type", CONTAINER, "accent_color", accentColor, "components", List.copyOf(children));
    }

    private static Map<String, Object> text(String content) {
        return Map.of("type", TEXT_DISPLAY, "content", content);
    }

    private static Map<String, Object> separator(boolean divider) {
        return Map.of("type", SEPARATOR, "divider", divider, "spacing", SPACING_SMALL);
    }

    private static Map<String, Object> mediaGallery(String url, String description) {
        Map<String, Object> item = new HashMap<>();
        item.put("media", Map.of("url", url));
        if (description != null && !description.isBlank()) {
            item.put("description", description.length() > 1024 ? description.substring(0, 1023) + "…" : description);
        }
        return Map.of("type", MEDIA_GALLERY, "items", List.of(item));
    }

    static boolean isInternalAttachment(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        return lower.contains(".cluster.local")
                || lower.contains("garage")
                || lower.contains("localhost")
                || lower.contains("127.0.0.1")
                || lower.contains("/discord-gateway-attachments/");
    }

    static String extractFilename(String url) {
        if (url == null || url.isBlank()) return "search-image.jpg";
        int lastSlash = url.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < url.length() - 1) {
            String name = url.substring(lastSlash + 1);
            int q = name.indexOf('?');
            if (q > 0) name = name.substring(0, q);
            if (name.contains(".")) return name;
        }
        return "search-image.jpg";
    }

    private Map<String, Object> buildNavigationRow(SearchSession session, HitItem currentItem) {
        List<Map<String, Object>> buttons = new ArrayList<>();
        buttons.add(button(STYLE_SECONDARY, "search:prev:" + session.id(), "◀ Anterior", !session.hasPrevious()));
        buttons.add(button(STYLE_SECONDARY, "search:rand:" + session.id(), "🎲 Aleatório", session.totalResults() <= 1));
        buttons.add(button(STYLE_PRIMARY, "search:next:" + session.id(), "Próximo ▶", !session.hasNext()));

        if (currentItem.url() != null && currentItem.url().startsWith("http")) {
            buttons.add(Map.of(
                    "type", BUTTON,
                    "style", STYLE_LINK,
                    "url", currentItem.url(),
                    "label", "🌐 Acessar"
            ));
        }

        return Map.of("type", ACTION_ROW, "components", buttons);
    }

    private static Map<String, Object> button(int style, String customId, String label, boolean disabled) {
        return Map.of(
                "type", BUTTON,
                "style", style,
                "custom_id", customId,
                "label", label,
                "disabled", disabled
        );
    }

    private String formatTitleLink(HitItem item) {
        String title = formatTitle(item.title()).replace("[", "\\[").replace("]", "\\]");
        if (item.url() != null && item.url().startsWith("http")) {
            return "[" + title + "](" + item.url().replace(")", "%29").replace(" ", "%20") + ")";
        }
        return title;
    }

    private String formatTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Sem título";
        }
        String clean = raw.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
        return clean.length() > MAX_TITLE_LENGTH ? clean.substring(0, MAX_TITLE_LENGTH - 1) + "…" : clean;
    }

    private String formatDescription(HitItem item) {
        StringBuilder sb = new StringBuilder();
        if (item.snippet() != null && !item.snippet().isBlank()) {
            String snippet = item.snippet().replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
            if (snippet.length() > MAX_DESC_LENGTH - 100) {
                snippet = snippet.substring(0, MAX_DESC_LENGTH - 100) + "…";
            }
            sb.append(snippet);
        }
        if (item.url() != null && !item.url().isBlank()) {
            if (!sb.isEmpty()) sb.append("\n");
            sb.append("-# 🔗 ").append(item.url());
        }
        return sb.toString();
    }

    private int colorForType(SearchType type) {
        return switch (type) {
            case WEB -> 0x5865F2;
            case IMAGE -> 0xE67E22;
            case FILE -> 0x9B59B6;
            case NEWS -> 0x3498DB;
        };
    }

    private String categoryLabel(SearchType type) {
        return switch (type) {
            case WEB -> "Web";
            case IMAGE -> "Imagem";
            case FILE -> "Arquivo";
            case NEWS -> "Notícia";
        };
    }
}
