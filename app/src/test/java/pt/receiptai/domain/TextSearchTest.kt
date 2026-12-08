package pt.receiptai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSearchTest {

    @Test
    fun `cada palavra pode estar em qualquer sitio e em qualquer ordem`() {
        assertTrue(TextSearch.matches("arroz frango", listOf("Arroz de frango")))
        assertTrue(TextSearch.matches("arroz frango", listOf("Frango com arroz")))
        assertTrue(TextSearch.matches("ango", listOf("Frango"))) // no meio da palavra também conta
        assertFalse(TextSearch.matches("arroz pato", listOf("Arroz de frango"))) // TODAS as palavras têm de aparecer
    }

    @Test
    fun `nao liga a maiusculas nem a acentos`() {
        assertTrue(TextSearch.matches("pao", listOf("Pão de forma")))
        assertTrue(TextSearch.matches("PÃO", listOf("pao de forma")))
        assertTrue(TextSearch.matches("acucar", listOf("Açúcar amarelo")))
    }

    @Test
    fun `cada palavra pode estar num texto diferente`() {
        // A receita chama-se "Frango assado" e o limão é um dos ingredientes.
        assertTrue(TextSearch.matches("frango limao", listOf("Frango assado", "Batatas", "Limão")))
        // O fim de um texto não se cola ao início do seguinte ("Ovo" + "Sal" não faz "ovosal").
        assertFalse(TextSearch.matches("ovosal", listOf("Ovo", "Sal")))
    }

    @Test
    fun `pesquisa vazia ou so com espacos encontra tudo`() {
        val items = listOf("Leite", "Pão", "Ovos")
        assertEquals(items, TextSearch.filter(items, "") { listOf(it) })
        assertEquals(items, TextSearch.filter(items, "   ") { listOf(it) })
    }

    @Test
    fun `filtrar mantem a ordem original`() {
        val items = listOf("Leite meio gordo", "Pão", "Leite de soja", "Doce de leite")
        assertEquals(
            listOf("Leite meio gordo", "Leite de soja", "Doce de leite"),
            TextSearch.filter(items, "leite") { listOf(it) },
        )
    }
}
