package com.besha.recallai.feature.ask.presentation

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import com.besha.recallai.core.model.ChatMessage
import com.besha.recallai.core.model.ChatMessageStatus
import com.besha.recallai.core.model.ChatRole
import com.besha.recallai.core.model.Citation
import com.besha.recallai.core.model.MarkedSegment
import org.junit.jupiter.api.Test

/* Break vectors: markers without a citation, adjacent markers, a no-answer and a failure after questions,
 * an assistant message with no question before it. */
class ChatItemsMapperTest {

    private fun msg(id: String, role: ChatRole, content: String, status: ChatMessageStatus = ChatMessageStatus.ANSWERED, citations: List<Citation> = emptyList()) =
        ChatMessage(id, role, content, citations, status, 0)

    private fun citation(n: Int) = Citation(n, "d1", "Doc", n * 3, "c$n", "quote $n")

    @Test
    fun `answers keep their question and drop markers without a citation`() {
        val items = buildChatItems(
            thread = listOf(
                msg("u1", ChatRole.USER, "How?"),
                msg("a1", ChatRole.ASSISTANT, "Like this [1][2]. Not [3].", citations = listOf(citation(1), citation(2))),
            ),
            streaming = null,
            localFailure = null,
        )
        val answer = items[1] as ChatItemUi.Answer
        assertThat(answer.segments).containsExactly(
            MarkedSegment.Text("Like this "),
            MarkedSegment.Marker(1),
            MarkedSegment.Marker(2),
            MarkedSegment.Text(". Not [3]."),
        )
        assertThat(answer.citations.map { it.question to it.page }).containsExactly("How?" to 3, "How?" to 6)
    }

    @Test
    fun `no-answer and failed items know their question`() {
        val items = buildChatItems(
            thread = listOf(
                msg("a0", ChatRole.ASSISTANT, "", ChatMessageStatus.FAILED),
                msg("u1", ChatRole.USER, "Tax?"),
                msg("a1", ChatRole.ASSISTANT, "", ChatMessageStatus.NO_ANSWER),
            ),
            streaming = null,
            localFailure = null,
        )
        assertThat((items[0] as ChatItemUi.Failed).question).isEqualTo(null)
        assertThat((items[2] as ChatItemUi.NoAnswer).question).isEqualTo("Tax?")
    }

    @Test
    fun `the streaming answer comes last and hides a local failure`() {
        val items = buildChatItems(
            thread = listOf(msg("p", ChatRole.USER, "Q", ChatMessageStatus.PENDING)),
            streaming = StreamingAnswer(text = "Part", sourceCount = 2),
            localFailure = LocalFailure("old"),
        )
        assertThat(items.map { it.key }).containsExactly("p", "streaming")
    }
}
