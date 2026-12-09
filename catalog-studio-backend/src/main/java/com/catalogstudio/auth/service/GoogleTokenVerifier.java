package com.catalogstudio.auth.service;

public interface GoogleTokenVerifier {

    VerifiedGoogleUser verify(String idToken, String expectedClientId);

    record VerifiedGoogleUser(
            String sub,
            String email,
            boolean emailVerified,
            String name
    ) {}
}
