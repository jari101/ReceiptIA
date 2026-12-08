package pt.receiptai.domain

/**
 * A pesquisa das barras de pesquisa (Receitas, Ingredientes e Lista de compras).
 *
 * Regra: cada palavra escrita tem de aparecer em ALGUM sítio, em qualquer ordem e em
 * qualquer parte da palavra. Não liga a maiúsculas nem a acentos.
 *  - "arroz frango" encontra "Arroz de frango" e também "Frango com arroz";
 *  - "pao" encontra "Pão de forma";
 *  - "frango limao" encontra a receita "Frango assado" se um dos ingredientes for "Limão"
 *    (cada palavra pode estar num texto diferente).
 *
 * Usa o mesmo [Normalizer] dos Registos, por isso as medidas ("1L", "500g") não contam.
 */
object TextSearch {

    /** As palavras da pesquisa, já sem acentos nem maiúsculas: "  Arroz   FRANGO " -> ["arroz", "frango"]. */
    fun words(query: String): List<String> =
        Normalizer.normalize(query).split(' ').filter { it.isNotBlank() }

    /** true se TODAS as palavras de [query] aparecem nos [texts]. Uma pesquisa vazia encontra tudo. */
    fun matches(query: String, texts: List<String>): Boolean = containsAll(words(query), texts)

    /**
     * Os elementos de [items] que combinam com [query], pela mesma ordem.
     * [texts] diz onde procurar em cada elemento (ex.: o nome da receita e os ingredientes).
     */
    fun <T> filter(items: List<T>, query: String, texts: (T) -> List<String>): List<T> {
        val wanted = words(query) // limpa a pesquisa UMA vez, e não uma vez por elemento
        if (wanted.isEmpty()) return items
        return items.filter { containsAll(wanted, texts(it)) }
    }

    private fun containsAll(wanted: List<String>, texts: List<String>): Boolean {
        if (wanted.isEmpty()) return true
        // Junta os textos com um espaço: assim uma palavra nunca "cola" o fim de um texto ao início do outro.
        val haystack = texts.joinToString(" ") { Normalizer.normalize(it) }
        return wanted.all { haystack.contains(it) }
    }
}
