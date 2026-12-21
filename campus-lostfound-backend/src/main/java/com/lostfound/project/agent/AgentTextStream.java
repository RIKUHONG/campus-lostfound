package com.lostfound.project.agent;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Only retain a possible follow-up marker prefix, never buffer whole lines. */
public final class AgentTextStream {
    private static final String MARKER = "【追问】";
    private final Consumer<String> output;
    private final StringBuilder pending = new StringBuilder();
    private final StringBuilder suggestions = new StringBuilder();
    private boolean tail;
    public AgentTextStream(Consumer<String> output) { this.output = output; }
    public void accept(String chunk) {
        if (chunk == null || chunk.isEmpty()) return;
        if (tail) { suggestions.append(chunk); return; }
        pending.append(chunk);
        int marker = pending.indexOf(MARKER);
        if (marker >= 0) {
            emit(pending.substring(0, marker));
            suggestions.append(pending.substring(marker + MARKER.length()));
            pending.setLength(0); tail = true; return;
        }
        int hold = 0;
        for (int i = 1; i < MARKER.length() && i <= pending.length(); i++)
            if (pending.toString().endsWith(MARKER.substring(0, i))) hold = i;
        int length = pending.length() - hold;
        emit(pending.substring(0, length)); pending.delete(0, length);
    }
    public List<String> finish() {
        emit(pending.toString()); pending.setLength(0);
        return Arrays.stream(suggestions.toString().split("[；;\\n]"))
                .map(String::trim).filter(s -> !s.isBlank()).limit(3).toList();
    }
    private void emit(String s) { if (!s.isEmpty()) output.accept(s); }
}
