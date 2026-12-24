package com.linflame.xposedsmscode.xp.hook.code.action.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.UUID;

/** 同卡同码 15 秒内只推送一次，避免手表重复镜像。只在内存留有限条加盐摘要。 */
final class NotificationPostWindow {
    private static final long WINDOW_MS = 15_000L;
    private static final int LIMIT = 32;
    private final byte[] salt = UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8);
    private final ArrayDeque<Post> recent = new ArrayDeque<>();

    private record Post(long time, Integer subId, Integer slot, byte[] digest, String tag) {
        boolean differentCard(Integer otherSub, Integer otherSlot) {
            if (known(subId) && known(otherSub)) return !subId.equals(otherSub);
            return known(slot) && known(otherSlot) && !slot.equals(otherSlot);
        }

        private static boolean known(Integer value) {
            return value != null && value >= 0;
        }
    }

    synchronized boolean reserve(long now, Integer subId, Integer slot, String code, String tag) {
        recent.removeIf(post -> now - post.time >= WINDOW_MS);
        byte[] digest = digest(code);
        for (Post post : recent) {
            if (!post.differentCard(subId, slot) && Arrays.equals(post.digest, digest)) return false;
        }
        if (recent.size() >= LIMIT) recent.removeFirst();
        recent.addLast(new Post(now, subId, slot, digest, tag));
        return true;
    }

    /** 两条发送路径都失败时撤回本次占位，不干扰其它卡或新的通知。 */
    synchronized void release(String tag) {
        recent.removeIf(post -> post.tag.equals(tag));
    }

    private byte[] digest(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return digest.digest(code.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
