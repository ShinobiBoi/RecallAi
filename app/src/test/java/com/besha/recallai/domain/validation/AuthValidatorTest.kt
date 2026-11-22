package com.besha.recallai.domain.validation

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class AuthValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "\t\n"])
    fun `blank email is EMPTY`(email: String) {
        assertThat(AuthValidator.validateEmail(email)).isEqualTo(EmailError.EMPTY)
    }

    @ParameterizedTest
    @ValueSource(strings = ["amira", "amira@", "@example.com", "amira@example", "amira@example.c", "a b@example.com", "a@@example.com"])
    fun `malformed email is INVALID`(email: String) {
        assertThat(AuthValidator.validateEmail(email)).isEqualTo(EmailError.INVALID)
    }

    @ParameterizedTest
    @ValueSource(strings = ["amira@example.com", "  amira@example.com  ", "first.last+tag@sub.example.co", "ü@exämple.de"])
    fun `well-formed email is valid, surrounding whitespace ignored`(email: String) {
        assertThat(AuthValidator.validateEmail(email)).isNull()
    }

    @Test
    fun `new password must be at least 8 characters, boundary included`() {
        assertThat(AuthValidator.validateNewPassword("")).isEqualTo(PasswordError.EMPTY)
        assertThat(AuthValidator.validateNewPassword("1234567")).isEqualTo(PasswordError.TOO_SHORT)
        assertThat(AuthValidator.validateNewPassword("12345678")).isNull()
    }

    @Test
    fun `existing password only has to be non-empty`() {
        assertThat(AuthValidator.validateExistingPassword("")).isEqualTo(PasswordError.EMPTY)
        assertThat(AuthValidator.validateExistingPassword("a")).isNull()
    }

    @Test
    fun `name must contain a non-space character`() {
        assertThat(AuthValidator.isNameValid("   ")).isFalse()
        assertThat(AuthValidator.isNameValid(" Amira ")).isTrue()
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
        assertThat(AuthValidator.passwordStrength(password)).isEqualTo(expected)
    }

    @Test
    fun `emoji counts as a symbol and strength never exceeds max`() {
        assertThat(AuthValidator.passwordStrength("abcdefg😀")).isEqualTo(2)
        assertThat(AuthValidator.passwordStrength("a1!b2@c3#d4\$😀")).isEqualTo(AuthValidator.MAX_STRENGTH)
    }
}
