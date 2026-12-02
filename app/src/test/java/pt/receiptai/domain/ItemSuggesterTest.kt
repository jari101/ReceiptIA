package pt.receiptai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ItemSuggesterTest {

    private val day = LocalDate.of(2026, 11, 20)

    private fun line(receipt: Long, daysAgo: Long, name: String, cents: Long, qty: Double = 1.0) =
        PurchaseLine(receipt, day.minusDays(daysAgo), name, Normalizer.normalize(name), qty, cents)

    private val history = listOf(
        line(1, 30, "LEITE M.GORDO MIMOSA 1L", 85),
        line(2, 10, "Leite Mimosa 1L", 89),
        line(2, 10, "Pão de forma", 145),
        line(3, 3, "Leite achocolatado", 2 * 120, qty = 2.0),
        line(3, 3, "Desconto leite", -20),
        line(4, 1, "Doce de leite", 299),
    )

    @Test
    fun `o catalogo junta as compras do mesmo produto`() {
        val catalog = ItemSuggester.catalog(history)
        val mimosa = catalog.single { it.normalizedName == "leite mimosa" }

        assertEquals("Leite Mimosa 1L", mimosa.name) // o nome do recibo mais recente
        assertEquals(89L, mimosa.lastUnitPriceCents) // o último preço, não o mais antigo
        assertEquals(day.minusDays(10), mimosa.lastDate)
        // "LEITE M.GORDO MIMOSA" e "Leite Mimosa" são chaves diferentes -> 2 produtos.
        assertEquals(1, mimosa.timesBought)
    }

    @Test
    fun `o preco e de uma unidade e os descontos ficam de fora`() {
        val catalog = ItemSuggester.catalog(history)
        assertEquals(120L, catalog.single { it.name == "Leite achocolatado" }.lastUnitPriceCents)
        assertTrue(catalog.none { it.name.startsWith("Desconto") })
    }

    @Test
    fun `procura pelo inicio das palavras, do mais recente para o mais antigo`() {
        val catalog = ItemSuggester.catalog(history)
        assertEquals(
            listOf("Doce de leite", "Leite achocolatado", "Leite Mimosa 1L", "LEITE M.GORDO MIMOSA 1L"),
            ItemSuggester.search(catalog, "lei").map { it.name },
        )
        // Várias palavras: todas têm de aparecer.
        assertEquals(
            listOf("Leite Mimosa 1L", "LEITE M.GORDO MIMOSA 1L"),
            ItemSuggester.search(catalog, "Lei mim").map { it.name },
        )
        // "eite" está no MEIO de "leite": não conta.
        assertTrue(ItemSuggester.search(catalog, "eite").isEmpty())
    }

    @Test
    fun `nao liga a acentos nem maiusculas`() {
        val catalog = ItemSuggester.catalog(history)
        assertEquals(listOf("Pão de forma"), ItemSuggester.search(catalog, "PAO").map { it.name })
        assertEquals(listOf("Pão de forma"), ItemSuggester.search(catalog, "pã").map { it.name })
    }

    @Test
    fun `texto curto, nome completo e limite`() {
        val catalog = ItemSuggester.catalog(history)
        assertTrue(ItemSuggester.search(catalog, "l").isEmpty()) // menos de 2 letras
        assertTrue(ItemSuggester.search(catalog, "   ").isEmpty())
        // Já escreveste o nome todo: esse sai da lista, os outros ficam.
        assertEquals(
            listOf("LEITE M.GORDO MIMOSA 1L"),
            ItemSuggester.search(catalog, "leite mimosa 1l").map { it.name },
        )
        assertEquals(2, ItemSuggester.search(catalog, "lei", limit = 2).size)
    }

    @Test
    fun `preco para a quantidade escrita`() {
        val s = ItemSuggestion("Leite", "leite", 89, day, 1)
        assertEquals(89L, s.priceFor(1.0))
        assertEquals(267L, s.priceFor(3.0))
        assertEquals(45L, s.priceFor(0.5))
        assertEquals(89L, s.priceFor(0.0)) // quantidade inválida conta como 1
    }
}
