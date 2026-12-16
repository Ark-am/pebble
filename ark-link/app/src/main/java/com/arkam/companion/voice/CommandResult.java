package com.arkam.companion.voice;

/** The outcome of a command and the short reply the watch shows for it. */
final class CommandResult {
    // Must match the RESULT_* values in the watch app's main.c.
    static final int OK = 0;
    static final int FAILED = 1;
    static final int NOT_UNDERSTOOD = 2;
    static final int PERMISSION_REQUIRED = 3;

    final int code;
    final String reply;
    /** A corrected phrase for the watch to offer as "Did you mean...?", or null. */
    final String suggestion;
    /** Contact names, one per line, for the watch to list as "Which one?", or null. */
    final String choices;

    private CommandResult(int code, String reply, String suggestion, String choices) {
        this.code = code;
        this.reply = reply;
        this.suggestion = suggestion;
        this.choices = choices;
    }

    private CommandResult(int code, String reply) {
        this(code, reply, null, null);
    }

    static CommandResult ok(String reply) {
        return new CommandResult(OK, reply);
    }

    static CommandResult failed(String reply) {
        return new CommandResult(FAILED, reply);
    }

    static CommandResult notUnderstood(String reply) {
        return new CommandResult(NOT_UNDERSTOOD, reply);
    }

    static CommandResult suggest(String suggestion) {
        return new CommandResult(NOT_UNDERSTOOD, "Did you mean \u201c" + suggestion + "\u201d?", suggestion, null);
    }

    /**
     * Asks which of several contacts was meant. The reply names them too, for a
     * watch app too old to show the list.
     */
    static CommandResult choose(String reply, java.util.List<String> names) {
        java.util.StringJoiner rows = new java.util.StringJoiner("\n");
        for (String name : names) {
            rows.add(name);
        }
        return new CommandResult(NOT_UNDERSTOOD, reply, null, rows.toString());
    }

    static CommandResult permissionRequired(String reply) {
        return new CommandResult(PERMISSION_REQUIRED, reply);
    }
}
