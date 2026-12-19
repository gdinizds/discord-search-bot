package dev.gdinizds.discordsearchbot.domain.model;

import java.util.List;
import java.util.Map;

public record OutboundResponse(
        String responseType,
        String interactionToken,
        String messageId,
        String channelId,
        String correlationId,
        List<Map<String, Object>> components,
        List<Attachment> attachments,
        Boolean finished
) {
    public record Attachment(String url, String name, String description) {}

    public static OutboundResponse hookReply(String interactionToken, String correlationId,
                                             List<Map<String, Object>> components,
                                             List<Attachment> attachments, boolean finished) {
        return new OutboundResponse("DEFERRED_REPLY", interactionToken, null, null, correlationId, components, attachments, finished);
    }

    public static OutboundResponse updateMessage(String interactionToken, String channelId, String originMessageId, String correlationId,
                                                 List<Map<String, Object>> components, List<Attachment> attachments) {
        return new OutboundResponse("UPDATE_MESSAGE", interactionToken, originMessageId, channelId, correlationId, components, attachments, true);
    }

    public static OutboundResponse channelReply(String channelId, String originMessageId, String correlationId,
                                                List<Map<String, Object>> components, List<Attachment> attachments) {
        return new OutboundResponse("REPLY", null, originMessageId, channelId, correlationId, components, attachments, null);
    }

    public static OutboundResponse ephemeralReply(String interactionToken, String correlationId, String text, boolean finished) {
        return new OutboundResponse("EPHEMERAL_REPLY", interactionToken, null, null, correlationId,
                List.of(Map.of("type", 10, "content", text)), null, finished);
    }
}
