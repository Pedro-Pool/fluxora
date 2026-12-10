package com.fluxora.dto;

import com.fluxora.dto.request.SubtaskRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SubtaskRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    @DisplayName("Should accept a valid subtask request")
    void test_01() {
        SubtaskRequest request = new SubtaskRequest(
                "Study Java",
                "Review Spring Boot concepts"
        );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject a blank title")
    void test_02() {
        SubtaskRequest request = new SubtaskRequest(" ", null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject a title longer than 150 characters")
    void test_03() {
        SubtaskRequest request = new SubtaskRequest(
                "A".repeat(151),
                null
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should reject a description longer than 1000 characters")
    void test_04() {
        SubtaskRequest request = new SubtaskRequest(
                "Study Java",
                "A".repeat(1001)
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    @DisplayName("Should accept a request without a description")
    void test_05() {
        SubtaskRequest request = new SubtaskRequest(
                "Study Java",
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }
}