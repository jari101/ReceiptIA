package pt.receiptai.domain

import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Um produto que já compraste. É o que aparece na lista por baixo do campo
 * quando escreves um produto à mão (no recibo ou na lista de compras).
 */
data class ItemSuggestion(
    /** O nome como estava no recibo mais recente (ex.: "Leite Mimosa 1L"). */
    val name: String,
    /** A "chave" usada para comparar (ex.: "leite mimosa"). */
    val normalizedName: String,
    /** Quanto custou UMA unidade da última vez, em cêntimos. */
    val lastUnitPriceCents: Long,
    /** O dia em que o compraste pela última vez. */
    val lastDate: LocalDate,
    /** Em quantos recibos diferentes aparece. */
    val timesBought: Int,
) {
    /** O preço para [quantity] unidades: é o que vai para o campo "€" do recibo. */
    fun priceFor(quantity: Double): Long =
        (lastUnitPriceCents * (if (quantity > 0) quantity else 1.0)).roundToLong()
}

/**
 * Autocompletar com o histórico de compras.
 *
 * Funciona em 2 passos, para a app não ficar lenta enquanto escreves:
 *  1. [catalog]: junta todas as compras por produto. Faz-se UMA vez (quando o histórico muda).
 *  2. [search]: filtra esse catálogo pelo texto escrito. Faz-se a cada letra, e é rápido
 *     porque o catálogo tem só uma linha por produto (e não uma por compra).
 */
object ItemSuggester {
    /** Só começa a sugerir a partir de 2 letras (com 1 letra aparecia quase tudo). */
    const val MIN_CHARS = 2

    /** No máximo 5 sugestões, para a lista caber no ecrã com o teclado aberto. */
    const val MAX_RESULTS = 5

    /**
     * Um produto por linha, do comprado há MENOS tempo para o comprado há mais tempo.
     * As linhas com preço 0 ou negativo (descontos, talões) ficam de fora.
     */
    fun catalog(history: List<PurchaseLine>): List<ItemSuggestion> =
        history
            .filter { it.totalCents > 0 && it.name.isNotBlank() }
            .groupBy { it.normalizedName.ifBlank { it.name.trim().lowercase() } }
            .map { (key, lines) ->
                // A compra mais recente: a data mais nova; no mesmo dia, o recibo guardado depois.
                val last = lines.maxWith(compareBy<PurchaseLine> { it.date }.thenBy { it.receiptId })
                val quantity = if (last.quantity > 0) last.quantity else 1.0
                ItemSuggestion(
                    name = last.name.trim(),
                    normalizedName = key,
                    lastUnitPriceCents = (last.totalCents / quantity).roundToLong(),
                    lastDate = last.date,
                    timesBought = lines.map { it.receiptId }.distinct().size,
                )
            }
            .sortedWith(
                compareByDescending<ItemSuggestion> { it.lastDate }
                    .thenByDescending { it.timesBought }
                    .thenBy { it.name },
            )

    /**
     * Os produtos do [catalog] que combinam com o que escreveste ([typed]).
     *
     * Cada palavra escrita tem de ser o INÍCIO de uma palavra do produto, sem ligar a
     * maiúsculas nem a acentos: "lei mim" encontra "LEITE M.GORDO MIMOSA 1L" e "pao" encontra "Pão de forma".
     * A ordem é a do catálogo (o mais recente primeiro).
     */
    fun search(catalog: List<ItemSuggestion>, typed: String, limit: Int = MAX_RESULTS): List<ItemSuggestion> {
        val text = typed.trim()
        if (text.length < MIN_CHARS) return emptyList()
        val wanted = Normalizer.normalize(text).split(' ').filter { it.isNotBlank() }
        if (wanted.isEmpty()) return emptyList()
        return catalog.asSequence()
            .filter { product ->
                val words = product.normalizedName.split(' ')
                wanted.all { w -> words.any { it.startsWith(w) } }
            }
            // Se já escreveste o nome todo, não vale a pena sugerir o mesmo.
            .filterNot { it.name.equals(text, ignoreCase = true) }
            .take(limit)
            .toList()
    }
}
