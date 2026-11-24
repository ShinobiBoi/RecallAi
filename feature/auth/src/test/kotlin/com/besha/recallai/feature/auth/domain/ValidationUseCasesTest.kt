package com.besha.recallai.feature.auth.domain

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.feature.auth.domain.usecase.GetPasswordStrengthUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateEmailUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateNameUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidatePasswordUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

/*
 * Break vectors: blank/whitespace-only input; malformed emails; invisible characters a paste can
 * smuggle in (zero-width space, NUL, BOM, NBSP); non-ASCII but valid addresses (IDN, combining
 * accents, RTL); a 10k-char string; the 8-character boundary; emoji that are 2+ UTF-16 units long;
 * whitespace vs symbol in the strength score.
 */
class ValidationUseCasesTest {

    private val validateName = ValidateNameUseCase()
    private val validateEmail = ValidateEmailUseCase()
    private val validatePassword = ValidatePasswordUseCase()
    private val passwordStrength = GetPasswordStrengthUseCase()

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "\t\n"])
    fun `blank email is EMPTY`(email: String) {
        assertThat(validateEmail(email)).isEqualTo(Result.Error(EmailValidationError.EMPTY))
    }

    @ParameterizedTest
    @ValueSource(strings = ["amira", "amira@", "@example.com", "amira@example", "amira@example.c", "a b@example.com", "a@@example.com"])
    fun `malformed email is INVALID`(email: String) {
        assertThat(validateEmail(email)).isEqualTo(Result.Error(EmailValidationError.INVALID))
    }

    @ParameterizedTest
    @ValueSource(strings = ["ami​ra@example.com", "amira@exa\u0000mple.com", "﻿amira@example.com", "amira@example .com"])
    fun `invisible or control characters inside an email are INVALID`(email: String) {
        assertThat(validateEmail(email)).isEqualTo(Result.Error(EmailValidationError.INVALID))
    }

    @ParameterizedTest
    @ValueSource(strings = ["amira@example.com", "  amira@example.com  ", "first.last+tag@sub.example.co", "ü@exämple.de", "émile@example.fr", "אמירה@example.com"])
    fun `well-formed email is valid, surrounding whitespace ignored`(email: String) {
        assertThat(validateEmail(email)).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `a 10k-character email is judged without blowing up`() {
        val email = "a".repeat(10_000) + "@example.com"
        assertThat(validateEmail(email)).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `new password must be at least 8 characters, boundary included`() {
        assertThat(validatePassword("", PasswordCheck.NEW)).isEqualTo(Result.Error(PasswordValidationError.EMPTY))
        assertThat(validatePassword("1234567", PasswordCheck.NEW)).isEqualTo(Result.Error(PasswordValidationError.TOO_SHORT))
        assertThat(validatePassword("12345678", PasswordCheck.NEW)).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `emoji count as one character each toward the minimum length`() {
        // 7 code points but 10 UTF-16 units: must still be too short.
        assertThat(validatePassword("abcde😀👍", PasswordCheck.NEW))
            .isEqualTo(Result.Error(PasswordValidationError.TOO_SHORT))
        assertThat(validatePassword("abcdef😀👍", PasswordCheck.NEW)).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `existing password only has to be non-empty`() {
        assertThat(validatePassword("", PasswordCheck.EXISTING)).isEqualTo(Result.Error(PasswordValidationError.EMPTY))
        assertThat(validatePassword("a", PasswordCheck.EXISTING)).isEqualTo(Result.Success(Unit))
    }

    @Test
    fun `name must contain a non-space character`() {
        assertThat(validateName("   ")).isEqualTo(Result.Error(NameValidationError.EMPTY))
        assertThat(validateName(" Amira ")).isEqualTo(Result.Success(Unit))
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource(
        "abc, 0",
        "abcdefg, 0",
        "abcdefgh, 1",
        "'abcdefg ', 1", // whitespace is not a symbol
        "abcdefg1, 2",
        "abcdefg!, 2",
        "abcdef1!, 3",
        "12345678, 2",
    )
    fun `password strength scores each step`(password: String, expected: Int) {
        assertThat(passwordStrength(password)).isEqualTo(expected)
    }

    @Test
    fun `emoji counts as a symbol and strength never exceeds max`() {
        assertThat(passwordStrength("abcdefg😀")).isEqualTo(2)
        assertThat(passwordStrength("a1!b2@c3#d4\$😀")).isEqualTo(PasswordPolicy.MAX_STRENGTH)
    }
}
