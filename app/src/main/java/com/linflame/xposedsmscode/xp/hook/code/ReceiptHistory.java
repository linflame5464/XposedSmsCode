package com.linflame.xposedsmscode.xp.hook.code;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Only the local processing time and a SHA-256 receipt may cross the disk boundary. */
final class ReceiptHistory {
    static final long MAX_AGE_MS = 7L * 24 * 60 * 60_000;
    static final int MAX_ENTRIES = 2_000;
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private final Map<String, Long> entries = new LinkedHashMap<>();

    boolean contains(String hash) {
        return entries.containsKey(hash);
    }

    void add(String hash, long now) {
        if (!HASH.matcher(hash).matches()) throw new IllegalArgumentException("Invalid receipt");
        entries.put(hash, now);
        if (entries.size() > MAX_ENTRIES) entries.remove(entries.keySet().iterator().next());
    }

    boolean prune(long now) {
        return entries.values().removeIf(time -> time <= now - MAX_AGE_MS || time > now);
    }

    Map<String, Long> snapshot() {
        return new LinkedHashMap<>(entries);
    }

    boolean load(Path path, long now) throws IOException {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return false;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 512 * 1024) {
            throw new IOException("Invalid receipt file");
        }
        boolean dirty = false;
        try (BufferedReader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                int tab = line.indexOf('\t');
                try {
                    if (tab <= 0) throw new IllegalArgumentException();
                    long time = Long.parseLong(line.substring(0, tab));
                    if (time <= now - MAX_AGE_MS || time > now) {
                        dirty = true;
                        continue;
                    }
                    if (entries.size() >= MAX_ENTRIES) dirty = true;
                    add(line.substring(tab + 1), time);
                } catch (IllegalArgumentException malformed) {
                    dirty = true;
                }
            }
        }
        return dirty;
    }

    static void save(Path path, Map<String, Long> snapshot) throws IOException {
        Path tmp = Files.createTempFile(path.getParent(), ".receipts-", ".pending");
        try {
            try (BufferedWriter out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                for (Map.Entry<String, Long> item : snapshot.entrySet()) {
                    if (!HASH.matcher(item.getKey()).matches()) throw new IOException("Invalid receipt");
                    out.write(item.getValue() + "\t" + item.getKey() + "\n");
                }
            }
            Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
