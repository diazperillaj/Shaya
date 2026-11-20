package com.mobile.shaya.core.network

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkFactoryTest {

    @Test
    fun `el asistente vive en chat del mismo dominio`() {
        assertEquals(
            "https://demoshaya.duckdns.org/chat/api/v1/",
            NetworkFactory.chatBaseUrl("https://demoshaya.duckdns.org/api/v1/"),
        )
        assertEquals("http://127.0.0.1:8096/chat/api/v1/", NetworkFactory.chatBaseUrl("http://127.0.0.1:8096/api/v1"))
    }

    @Test
    fun `errores del backend en texto o lista de validacion`() {
        assertEquals("La cosecha está cerrada", parseHttpError(409, """{"detail":"La cosecha está cerrada"}""").message)
        assertEquals(
            "Indica los kg recogidos",
            parseHttpError(422, """{"detail":[{"loc":["body"],"msg":"Indica los kg recogidos"}]}""").message,
        )
    }
}
