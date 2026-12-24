package com.linflame.xposedsmscode.xp.hook.code;

/** Only BLOCK can short-circuit delivery. Skipped calls are not successful parses. */
public enum ParseResult {
    SKIPPED, NO_CODE, HANDLED, BLOCK, FAILED;

    public boolean isBlockSms() {
        return this == BLOCK;
    }
}
