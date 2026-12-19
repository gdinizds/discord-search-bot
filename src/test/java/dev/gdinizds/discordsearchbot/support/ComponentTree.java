package dev.gdinizds.discordsearchbot.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ComponentTree {

    private ComponentTree() {}

    public static String text(List<Map<String, Object>> components) {
        List<String> texts = new ArrayList<>();
        collect(components, 10, node -> texts.add(String.valueOf(node.get("content"))));
        return String.join("\n", texts);
    }

    public static List<Map<?, ?>> buttons(List<Map<String, Object>> components) {
        List<Map<?, ?>> buttons = new ArrayList<>();
        collect(components, 2, buttons::add);
        return buttons;
    }

    public static List<Map<?, ?>> ofType(List<Map<String, Object>> components, int type) {
        List<Map<?, ?>> found = new ArrayList<>();
        collect(components, type, found::add);
        return found;
    }

    private static void collect(List<?> nodes, int type, java.util.function.Consumer<Map<?, ?>> sink) {
        for (Object node : nodes) {
            if (node instanceof Map<?, ?> map) {
                if (map.get("type") instanceof Number n && n.intValue() == type) {
                    sink.accept(map);
                }
                if (map.get("components") instanceof List<?> children) {
                    collect(children, type, sink);
                }
                if (map.get("accessory") instanceof Map<?, ?> accessory) {
                    collect(List.of(accessory), type, sink);
                }
            }
        }
    }
}
