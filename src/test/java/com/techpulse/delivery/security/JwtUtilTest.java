package com.techpulse.delivery.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.techpulse.delivery.model.User;

class JwtUtilTest {

    @Test
    void rejectsBlankOrShortSecretsForHs256() {
        JwtUtil blank = new JwtUtil();
        ReflectionTestUtils.setField(blank, "secret", "  ");
        ReflectionTestUtils.setField(blank, "expiration", 60000L);
        assertThrows(IllegalStateException.class, blank::init);

        JwtUtil tooShort = new JwtUtil();
        ReflectionTestUtils.setField(tooShort, "secret", "short-secret-under-32-bytes");
        ReflectionTestUtils.setField(tooShort, "expiration", 60000L);
        assertThrows(IllegalStateException.class, tooShort::init);
    }

    @Test
    void generatesAndValidatesTokenAndRejectsTamperedOrWrongUser() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "unit-test-secret-key-minimum-32-characters-long");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 60000L);
        jwtUtil.init();

        User alice = new User("Alice", "alice@techpulse.dev", "hashed", "CONTRIBUTOR");
        User bob = new User("Bob", "bob@techpulse.dev", "hashed", "READER");

        String token = jwtUtil.generateToken(alice);

        assertEquals("alice@techpulse.dev", jwtUtil.extractUsername(token));
        assertTrue(jwtUtil.validateToken(token, alice));
        assertFalse(jwtUtil.validateToken(token, bob));
        assertFalse(jwtUtil.validateToken(token + "tamper", alice));
    }

    @Test
    void rejectsExpiredToken() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "unit-test-secret-key-minimum-32-characters-long");
        ReflectionTestUtils.setField(jwtUtil, "expiration", -1000L);
        jwtUtil.init();

        User alice = new User("Alice", "alice@techpulse.dev", "hashed", "READER");
        String expired = jwtUtil.generateToken(alice);

        assertFalse(jwtUtil.validateToken(expired, alice));
    }
}
