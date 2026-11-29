package com.besha.recallai.core.domain.usecase

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.core.domain.util.CollectionNameError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.Collection
import org.junit.jupiter.api.Test

/**
 * Break vectors: blank and whitespace-only names, invisible characters (zero-width space, BOM) that would
 * look empty or make two names look equal, emoji counted as 2 UTF-16 units, the 40 / 41 boundary, case and
 * spacing differences between duplicates, and renaming a collection to its own name.
 */
class ValidateCollectionNameUseCaseTest {

    private val validate = ValidateCollectionNameUseCase()
    private val existing = listOf(Collection("c1", "Subject A", emptyList(), 0, 0))

    @Test
    fun `trims and collapses inner whitespace`() {
        assertThat(validate("  Subject \t  B \n", existing)).isEqualTo(Result.Success("Subject B"))
    }

    @Test
    fun `blank or invisible-only names are empty`() {
        assertThat(validate("   ", existing)).isEqualTo(Result.Error(CollectionNameError.EMPTY))
        assertThat(validate("​﻿", existing)).isEqualTo(Result.Error(CollectionNameError.EMPTY))
    }

    @Test
    fun `invisible characters are removed before the duplicate check`() {
        assertThat(validate("Sub​ject A", existing)).isEqualTo(Result.Error(CollectionNameError.DUPLICATE))
    }

    @Test
    fun `duplicates ignore case and spacing`() {
        assertThat(validate("  subject   a ", existing)).isEqualTo(Result.Error(CollectionNameError.DUPLICATE))
    }

    @Test
    fun `renaming to its own name, in another case, is allowed`() {
        assertThat(validate("SUBJECT A", existing, renamingId = "c1")).isEqualTo(Result.Success("SUBJECT A"))
    }

    @Test
    fun `40 code points pass and 41 fail, emoji counting as one`() {
        val forty = "📚".repeat(40) // 80 UTF-16 units
        assertThat(validate(forty, existing)).isEqualTo(Result.Success(forty))
        assertThat(validate(forty + "a", existing)).isEqualTo(Result.Error(CollectionNameError.TOO_LONG))
    }

    @Test
    fun `length is checked after trimming`() {
        val name = "a".repeat(40)
        assertThat(validate("   $name   ", existing)).isEqualTo(Result.Success(name))
    }
}
