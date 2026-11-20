package com.mobile.shaya.features.assistant

import com.mobile.shaya.core.network.ShayaJson
import com.mobile.shaya.features.assistant.data.dto.ApiMessageDto
import com.mobile.shaya.features.assistant.domain.blocksToText
import com.mobile.shaya.features.assistant.domain.mapHistory
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatThreadTest {

    private fun msg(id: Int, role: String, content: String?, tool: String? = null) = ApiMessageDto(
        id, role, content?.let { ShayaJson.parseToJsonElement(it) }, tool, "2026-11-20T21:48:00Z",
    )

    @Test
    fun `texto plano o en bloques`() {
        assertEquals("Hola", blocksToText(JsonPrimitive("Hola")))
        assertEquals("Uno dos", blocksToText(ShayaJson.parseToJsonElement("""[{"type":"text","text":"Uno "},{"type":"text","text":"dos"}]""")))
        assertEquals("", blocksToText(null))
    }

    @Test
    fun `las consultas quedan como pasos de la respuesta que las siguio`() {
        val thread = mapHistory(
            listOf(
                msg(1, "user", "\"¿Cuánto café queda?\""),
                msg(2, "tool", "{}", tool = "estado_inventario"),
                msg(3, "assistant", """[{"type":"text","text":"Quedan 58 bolsas"}]"""),
                msg(4, "user", "\"¿Y ventas?\""),
                msg(5, "assistant", "\"Sin ventas este mes\""),
            ),
        )

        assertEquals(listOf(true, false, true, false), thread.map { it.fromUser })
        assertEquals("Quedan 58 bolsas", thread[1].text)
        assertEquals(listOf("estado_inventario"), thread[1].steps.map { it.tool })
        assertEquals(emptyList<String>(), thread[3].steps.map { it.tool })
    }
}
