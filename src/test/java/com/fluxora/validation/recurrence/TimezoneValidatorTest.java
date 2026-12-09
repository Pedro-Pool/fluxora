package com.fluxora.validation.recurrence;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimezoneValidatorTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory()
                .getValidator();
    }

    private TestRequest createRequest(String timezone) {
        return new TestRequest(timezone);
    }

    private record TestRequest(
            @ValidTimezone String timezone
    ) {
    }

    @Test
    @DisplayName("test_01 - Should accept America Sao Paulo timezone")
    void test_01() {
        TestRequest request = createRequest("America/Sao_Paulo");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_02 - Should accept Europe Lisbon timezone")
    void test_02() {
        TestRequest request = createRequest("Europe/Lisbon");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_03 - Should accept UTC timezone")
    void test_03() {
        TestRequest request = createRequest("UTC");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_04 - Should accept Asia Tokyo timezone")
    void test_04() {
        TestRequest request = createRequest("Asia/Tokyo");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_05 - Should reject invalid timezone")
    void test_05() {
        TestRequest request = createRequest("Invalid/Timezone");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_06 - Should reject unknown timezone")
    void test_06() {
        TestRequest request = createRequest("America/Unknown_City");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_07 - Should reject malformed timezone")
    void test_07() {
        TestRequest request = createRequest("NotATimezone");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_08 - Should accept null timezone")
    void test_08() {
        TestRequest request = createRequest(null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("test_09 - Should accept blank timezone")
    void test_09() {
        TestRequest request = createRequest("   ");

        assertTrue(validator.validate(request).isEmpty());
    }
}