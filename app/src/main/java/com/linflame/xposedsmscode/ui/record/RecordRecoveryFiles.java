package com.linflame.xposedsmscode.ui.record;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 仅处理单条记录的内部中转文件；不扫描子目录，不接受用户导出的备份。 */
final class RecordRecoveryFiles {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final Pattern NAME = Pattern.compile("CodeRecord_([1-9][0-9]{0,18})(?:_[0-9a-f]{32})?");

    private RecordRecoveryFiles() {}

    static File[] list(File directory) {
        if (directory == null || !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            return new File[0];
        }
        File[] files = directory.listFiles(file -> NAME.matcher(file.getName()).matches()
                && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS));
        return files == null ? new File[0] : files;
    }

    static boolean save(File directory, long date, String json) throws IOException {
        if (date <= 0 || directory == null || !Files.isDirectory(directory.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        ByteBuffer bytes = StandardCharsets.UTF_8.encode(json);
        if (!bytes.hasRemaining() || bytes.remaining() > MAX_BYTES) return false;

        // 同目录完成写入后再发布，避免读到半条记录；同毫秒不同记录不能互相覆盖。
        Path dir = directory.toPath();
        String name = "CodeRecord_" + date + "_" + UUID.randomUUID().toString().replace("-", "");
        Path pending = Files.createTempFile(dir, ".CodeRecord-", ".pending");
        try {
            try (FileChannel channel = FileChannel.open(pending,
                    StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
                while (bytes.hasRemaining()) channel.write(bytes);
                channel.force(true);
            }
            Files.move(pending, dir.resolve(name));
            return true;
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    /** 回调仅在数据库已提交或确认同一记录已存在时返回 true。 */
    static boolean restore(File directory, BiPredicate<Long, String> commit) {
        boolean complete = true;
        for (File file : list(directory)) {
            try {
                Matcher name = NAME.matcher(file.getName());
                if (!name.matches()) continue;
                long date = Long.parseLong(name.group(1));
                Path path = file.toPath();
                BasicFileAttributes before = attributes(path);
                byte[] original = read(path, before);
                String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(original)).toString();
                if (!commit.test(date, json)) {
                    complete = false;
                    continue;
                }

                // 旧版可能重用同名文件。提交期间若文件被替换或重写，留给下一轮处理。
                BasicFileAttributes now = attributes(path);
                if (!Objects.equals(before.fileKey(), now.fileKey()) || !Arrays.equals(original, read(path, now))) {
                    complete = false;
                    continue;
                }
                Files.delete(path);
            } catch (IOException | RuntimeException ignored) {
                // 不删除损坏或未确认的文件；单条失败不能中止其他记录的恢复。
                complete = false;
            }
        }
        return complete;
    }

    private static BasicFileAttributes attributes(Path file) throws IOException {
        return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    private static byte[] read(Path file, BasicFileAttributes attrs) throws IOException {
        if (!attrs.isRegularFile() || attrs.size() <= 0 || attrs.size() > MAX_BYTES) {
            throw new IOException("Invalid recovery file");
        }
        ByteBuffer buffer = ByteBuffer.allocate((int) attrs.size());
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            while (buffer.hasRemaining()) {
                if (channel.read(buffer) <= 0) throw new IOException("Incomplete recovery file");
            }
            if (channel.size() != attrs.size()) throw new IOException("Recovery file changed");
        }
        return buffer.array();
    }
}
