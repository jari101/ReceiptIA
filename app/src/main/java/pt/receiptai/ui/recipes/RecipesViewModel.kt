package pt.receiptai.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pt.receiptai.AppContainer
import pt.receiptai.data.db.PantryItemEntity
import pt.receiptai.data.db.RecipeWithIngredients
import java.time.LocalDate
import pt.receiptai.data.repo.toInfo
import pt.receiptai.domain.DietTag
import pt.receiptai.domain.MealType
import pt.receiptai.domain.RecipeMatch
import pt.receiptai.domain.RecipeMatcher
import pt.receiptai.domain.TextSearch

/** Uma receita pronta a mostrar: comparação com a despensa + quantidades + passos. */
data class RecipeCardData(
    val match: RecipeMatch,
    val amounts: Map<String, String>,
    val steps: List<String>,
    val isCustom: Boolean,
)

data class RecipesUiState(
    val loading: Boolean = true,
    val recipes: List<RecipeCardData> = emptyList(),
    val mealType: MealType? = null,
    val diets: Set<DietTag> = emptySet(),
    val cookMode: Boolean = false,
    val expanded: Set<Long> = emptySet(),
    val pantryCount: Int = 0,
    /** O que está escrito na barra de pesquisa. */
    val query: String = "",
)

private data class Filters(
    val mealType: MealType?,
    val diets: Set<DietTag>,
    val cookMode: Boolean,
    val expanded: Set<Long>,
    val query: String,
)

class RecipesViewModel(private val container: AppContainer) : ViewModel() {
    private val mealType = MutableStateFlow<MealType?>(null)
    private val cookMode = MutableStateFlow(false)
    private val expanded = MutableStateFlow<Set<Long>>(emptySet())
    private val query = MutableStateFlow("")

    private val filters = combine(mealType, container.settings.diets, cookMode, expanded, query, ::Filters)

    val state: StateFlow<RecipesUiState> = combine(container.recipes.recipes, container.pantry.active, filters) { recipes, pantry, f ->
        buildState(recipes, pantry, f.mealType, f.diets, f.cookMode, f.expanded, container.today(), f.query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipesUiState())

    fun toggleCookMode() = cookMode.update { !it }
    fun setMealType(type: MealType?) { mealType.value = type }
    fun setQuery(q: String) { query.value = q }
    fun toggleDiet(tag: DietTag) {
        val next = state.value.diets.let { if (tag in it) it - tag else it + tag }
        viewModelScope.launch { container.settings.setDiets(next) }
    }
    fun toggleExpanded(id: Long) = expanded.update { if (id in it) it - id else it + id }

    fun addMissingToShopping(card: RecipeCardData) {
        viewModelScope.launch { container.shopping.addAll(card.match.missing, isAuto = false) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { container.recipes.delete(id) }
    }

    companion object {
        fun buildState(
            recipes: List<RecipeWithIngredients>,
            pantry: List<PantryItemEntity>,
            mealType: MealType?,
            diets: Set<DietTag>,
            cookMode: Boolean,
            expanded: Set<Long>,
            today: LocalDate,
            query: String = "",
        ): RecipesUiState {
            // Só contam ingredientes que ainda estão dentro da validade.
            val available = pantry.filter { !it.expiresOn.isBefore(today) }.map { it.name }
            val byId = recipes.associateBy { it.recipe.id }
            // A pesquisa procura no nome da receita e nos ingredientes. Junta-se aos outros filtros
            // (tipo de refeição, dieta e "O que posso cozinhar?"): só aparece o que passa em TODOS.
            val searched = TextSearch.filter(recipes, query) { r -> listOf(r.recipe.name) + r.ingredients.map { it.name } }
            var matches = RecipeMatcher.match(searched.map { it.toInfo() }, available, mealType, diets)
            // "O que posso cozinhar?": só receitas com pelo menos metade dos ingredientes OBRIGATÓRIOS em casa.
            matches = if (cookMode) matches.filter { it.requiredCoverage >= 0.5f } else matches.sortedBy { it.recipe.name }
            return RecipesUiState(
                loading = false,
                recipes = matches.map { m ->
                    val r = byId.getValue(m.recipe.id)
                    RecipeCardData(m, r.ingredients.associate { it.name to it.amount }, r.recipe.steps.lines().filter { it.isNotBlank() }, r.recipe.isCustom)
                },
                mealType = mealType,
                diets = diets,
                cookMode = cookMode,
                expanded = expanded,
                pantryCount = available.size,
                query = query,
            )
        }
    }
}
