package de.zettsystems.starfare.auth.ui;

import de.zettsystems.gamesplatformapi.PlatformAccounts;
import org.jspecify.annotations.Nullable;

/** Lets unit tests of other packages sign in without a Spring context; returns the previous binding to restore. */
public final class TestSignIn {
    private TestSignIn() {
    }

    public static @Nullable PlatformAccounts bind(@Nullable PlatformAccounts accounts) {
        return UserContext.bind(accounts);
    }
}
