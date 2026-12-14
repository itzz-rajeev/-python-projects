package com.bibleauction.common;

/** A rule violation or invalid request. Carries a stable code the client can react to. */
public class GameException extends RuntimeException {

    public enum Kind { BAD_REQUEST, NOT_FOUND, CONFLICT, FORBIDDEN, RATE_LIMITED }

    private final Kind kind;
    private final String code;

    public GameException(Kind kind, String code, String message) {
        super(message);
        this.kind = kind;
        this.code = code;
    }

    public static GameException badRequest(String code, String message) {
        return new GameException(Kind.BAD_REQUEST, code, message);
    }

    public static GameException notFound(String code, String message) {
        return new GameException(Kind.NOT_FOUND, code, message);
    }

    public static GameException conflict(String code, String message) {
        return new GameException(Kind.CONFLICT, code, message);
    }

    public static GameException forbidden(String code, String message) {
        return new GameException(Kind.FORBIDDEN, code, message);
    }

    public static GameException rateLimited(String message) {
        return new GameException(Kind.RATE_LIMITED, "RATE_LIMITED", message);
    }

    public Kind getKind() {
        return kind;
    }

    public String getCode() {
        return code;
    }
}
