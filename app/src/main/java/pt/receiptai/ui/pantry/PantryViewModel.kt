package pt.receiptai.ui.pantry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pt.receiptai.AppContainer
import pt.receiptai.data.db.PantryItemEntity
import pt.receiptai.data.db.ShoppingItemEntity
import pt.receiptai.domain.ItemSuggester
import pt.receiptai.domain.ItemSuggestion
import pt.receiptai.domain.PurchaseLine
import pt.receiptai.domain.ShoppingListPlanner
import pt.receiptai.domain.ShoppingSuggestion
import pt.receiptai.domain.TextSearch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PantryRow(val id: Long, val name: String, val expiresOn: LocalDate, val daysLeft: Long)

data class PantryUiState(
    val loading: Boolean = true,
    val items: List<PantryRow> = emptyList(),
    val shopping: List<ShoppingItemEntity> = emptyList(),
    val suggestions: List<ShoppingSuggestion> = emptyList(),
    /** Os produtos que já compraste, para as sugestões ao escrever um "Novo produto". */
    val catalog: List<ItemSuggestion> = emptyList(),
    /** O que está escrito na pesquisa dos Ingredientes. */
    val ingredientsQuery: String = "",
    /** O que está escrito na pesquisa da Lista de compras. */
    val shoppingQuery: String = "",
)

/** As 2 pesquisas da Despensa: cada separador tem a sua. */
private data class Queries(val ingredients: String, val shopping: String)

class PantryViewModel(private val container: AppContainer) : ViewModel() {
    private val ingredientsQuery = MutableStateFlow("")
    private val shoppingQuery = MutableStateFlow("")
    private val queries = combine(ingredientsQuery, shoppingQuery, ::Queries)

    val state: StateFlow<PantryUiState> = combine(
        container.pantry.active,
        container.shopping.items,
        container.receipts.purchaseLines,
        queries,
    ) { pantry, shopping, history, q -> buildState(pantry, shopping, history, container.today(), q.ingredients, q.shopping) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PantryUiState())

    fun setIngredientsQuery(q: String) { ingredientsQuery.value = q }
    fun setShoppingQuery(q: String) { shoppingQuery.value = q }

    fun markUsed(id: Long) = launch { container.pantry.markUsed(id) }
    fun updateExpiry(id: Long, date: LocalDate) = launch { container.pantry.updateExpiry(id, date) }
    fun addIngredient(name: String) = launch { if (name.isNotBlank()) container.pantry.addManual(name) }

    fun addShopping(name: String) = launch { container.shopping.add(name) }
    fun addSuggestion(s: ShoppingSuggestion) = launch { container.shopping.add(s.name, isAuto = true) }
    // Junta as sugestões que estão no ecrã: com uma pesquisa escrita, só as que a pesquisa mostra.
    fun addAllSuggestions() = launch { container.shopping.addAll(state.value.suggestions.map { it.name }, isAuto = true) }
    fun toggle(item: ShoppingItemEntity) = launch { container.shopping.toggle(item) }
    fun delete(item: ShoppingItemEntity) = launch { container.shopping.delete(item) }
    // Apaga só os riscados que estão no ecrã: com uma pesquisa escrita, os riscados escondidos ficam.
    fun clearChecked() = launch { container.shopping.clearChecked(state.value.shopping.filter { it.checked }.map { it.id }) }

    private fun launch(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    companion object {
        fun buildState(
            pantry: List<PantryItemEntity>,
            shopping: List<ShoppingItemEntity>,
            history: List<PurchaseLine>,
            today: LocalDate,
            ingredientsQuery: String = "",
            shoppingQuery: String = "",
        ): PantryUiState {
            // Usa a lista TODA (e não só o que a pesquisa mostra): o que está escondido também já está na lista.
            val inList = shopping.filter { !it.checked }.map { it.normalizedName }.toSet()
            return PantryUiState(
                loading = false,
                items = TextSearch.filter(pantry, ingredientsQuery) { listOf(it.name) }
                    .map { PantryRow(it.id, it.name, it.expiresOn, ChronoUnit.DAYS.between(today, it.expiresOn)) },
                shopping = TextSearch.filter(shopping, shoppingQuery) { listOf(it.name) },
                // Não sugerir o que já está na lista. A pesquisa filtra ANTES do take(10),
                // para encontrar o produto mesmo que não estivesse entre os 10 primeiros.
                suggestions = TextSearch.filter(
                    ShoppingListPlanner.suggest(history, today).filter { it.normalizedName !in inList },
                    shoppingQuery,
                ) { listOf(it.name) }.take(10),
                // Também aqui: o que já está na lista não aparece nas sugestões ao escrever.
                catalog = ItemSuggester.catalog(history).filter { it.normalizedName !in inList },
                ingredientsQuery = ingredientsQuery,
                shoppingQuery = shoppingQuery,
            )
        }
    }
}
