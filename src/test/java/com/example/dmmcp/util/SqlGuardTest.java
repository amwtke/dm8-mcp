package com.example.dmmcp.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlGuardTest {

    @Test
    void acceptsReadonlyQueries() {
        assertDoesNotThrow(() -> SqlGuard.assertReadonlyQuery("select * from user_info"));
        assertDoesNotThrow(() -> SqlGuard.assertReadonlyQuery("with t as (select 1) select * from t"));
        assertDoesNotThrow(() -> SqlGuard.assertReadonlyQuery("select * from users where note = 'delete'"));
        assertDoesNotThrow(() -> SqlGuard.assertReadonlyQuery("/* hint */ select 1"));
    }

    @Test
    void rejectsMultipleStatements() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlGuard.assertReadonlyQuery("select 1; select 2"));
    }

    @Test
    void rejectsMutatingKeywords() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlGuard.assertReadonlyQuery("update users set name = 'x'"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlGuard.assertReadonlyQuery("with t as (delete from users returning id) select * from t"));
    }
}
