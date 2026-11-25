package com.hkust.marketplace.utils;

import com.hkust.marketplace.models.User;
import com.hkust.marketplace.models.UserRole;

import java.util.Optional;
import java.util.function.Function;

/**
 * The permission check an administrator-only write runs before it touches a row (2.2.1).
 *
 * <p>It lives here rather than on the screens because the rule is about the data: a caller that
 * reaches a service without going through the admin portal has to be refused just the same. The
 * identity it trusts is the session ({@link SessionManager}), never the {@code adminUsername} each
 * write carries — that string is the record of who pressed the button, and a caller can put
 * anything in it.
 *
 * <p>A refusal is a message, not an exception (9.5), because a refused write is an ordinary outcome
 * the caller shows to somebody.
 *
 * <p>No JavaFX type appears here (9.5.10).
 */
public final class AdminGuard {

    /* 2.2.1 No session and the wrong role share one sentence, so neither is disclosed (A4). */
    public static final String NOT_ADMIN = "Sign in as an administrator.";

    /* 2.2.1 BR-25: the account behind the session was deactivated or deleted since it signed in. */
    public static final String SESSION_ENDED = "Your session has ended. Sign in again.";

    private AdminGuard() {
    }

    /**
     * Decides whether the caller may perform an administrator-only write.
     *
     * @param accounts reads an account by username, used to re-check the session against the stored
     *                 row (2.2.3); null keeps the session as it is
     * @return empty when the write may go ahead, otherwise the sentence to refuse with
     */
    public static Optional<String> denial(Function<String, Optional<User>> accounts) {
        User user = SessionManager.getCurrentUser();
        if (user == null || user.getRole() != UserRole.ADMIN) {
            return Optional.of(NOT_ADMIN);
        }
        if (!SessionManager.refresh(accounts)) {
            return Optional.of(SESSION_ENDED);
        }
        return Optional.empty();
    }
}
