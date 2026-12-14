package com.bibleauction.auth;

import java.util.UUID;

public record UserPrincipal(UUID userId, String username) {
}
