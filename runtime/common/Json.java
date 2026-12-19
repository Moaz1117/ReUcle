import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/** Tiny JSON writer for the demo runtimes: Json.obj("k", v, ...), Json.arr(list, mapper). */
public final class Json {
    private Json() {}

    public static String obj(Object... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append(str(String.valueOf(kv[i]))).append(':').append(value(kv[i + 1]));
        }
        return sb.append('}').toString();
    }

    public static <T> String arr(Collection<T> items, java.util.function.Function<T, String> mapper) {
        return items.stream().map(mapper).collect(Collectors.joining(",", "[", "]"));
    }

    private static String value(Object v) {
        if (v == null) return "null";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        if (v instanceof RawJson r) return r.json();
        return str(v.toString());
    }

    public static String str(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    public static RawJson raw(String json) { return new RawJson(json); }

    public record RawJson(String json) {}

    public static String required(Map<String, String> q, String key) {
        String value = q.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing parameter: " + key);
        return value;
    }
}
