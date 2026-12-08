package pt.receiptai.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.receiptai.data.db.PantryItemEntity
import pt.receiptai.data.db.RecipeEntity
import pt.receiptai.data.db.RecipeIngredientEntity
import pt.receiptai.data.db.RecipeWithIngredients
import pt.receiptai.data.db.ShoppingItemEntity
import pt.receiptai.domain.MealType
import pt.receiptai.domain.Normalizer
import pt.receiptai.domain.PurchaseLine
import pt.receiptai.ui.pantry.PantryViewModel
import pt.receiptai.ui.recipes.RecipesViewModel
import java.time.LocalDate

/** As barras de pesquisa das Receitas, dos Ingredientes e da Lista de compras. */
class SearchStateTest {
    private val today = LocalDate.of(2026, 12, 8)

    // ---------- Receitas ----------

    private fun recipe(id: Long, name: String, type: MealType, vararg ingredients: String) = RecipeWithIngredients(
        RecipeEntity(id, name, type, minutes = 20, steps = "Cozinha.", tags = emptySet()),
        ingredients.map { RecipeIngredientEntity(recipeId = id, name = it, amount = "1") },
    )

    private val recipes = listOf(
        recipe(1, "Frango assado", MealType.JANTAR, "Frango", "Batatas", "Limão"),
        recipe(2, "Arroz de pato", MealType.ALMOCO, "Arroz", "Pato"),
        recipe(3, "Panquecas", MealType.PEQUENO_ALMOCO, "Ovos", "Farinha", "Leite"),
        recipe(4, "Bacalhau com natas", MealType.JANTAR, "Bacalhau", "Natas", "Batatas"),
    )

    private fun recipesFound(query: String, mealType: MealType? = null) =
        RecipesViewModel.buildState(recipes, emptyList(), mealType, emptySet(), false, emptySet(), today, query)
            .recipes.map { it.match.recipe.name }

    @Test
    fun `receitas - procura no nome e nos ingredientes`() {
        assertEquals(listOf("Arroz de pato"), recipesFound("pato"))
        // "batata" não está no nome de nenhuma receita, só nos ingredientes.
        assertEquals(listOf("Bacalhau com natas", "Frango assado"), recipesFound("batata"))
        // Uma palavra no nome e a outra num ingrediente.
        assertEquals(listOf("Frango assado"), recipesFound("frango limao"))
    }

    @Test
    fun `receitas - a pesquisa junta-se aos outros filtros`() {
        assertEquals(listOf("Bacalhau com natas", "Frango assado"), recipesFound("batata", MealType.JANTAR))
        assertEquals(emptyList<String>(), recipesFound("batata", MealType.ALMOCO))
    }

    @Test
    fun `receitas - sem pesquisa aparecem todas e a pesquisa fica no estado`() {
        assertEquals(4, recipesFound("").size)
        val state = RecipesViewModel.buildState(recipes, emptyList(), null, emptySet(), false, emptySet(), today, "pato")
        assertEquals("pato", state.query)
    }

    // ---------- Despensa ----------

    private fun pantry(id: Long, name: String) =
        PantryItemEntity(id, name, Normalizer.normalize(name), addedOn = today.minusDays(2), expiresOn = today.plusDays(5))

    private fun shopping(id: Long, name: String, checked: Boolean = false) =
        ShoppingItemEntity(id, name, Normalizer.normalize(name), checked = checked)

    /** "Iogurte natural" comprado de 7 em 7 dias, 4 vezes: a lista automática sugere-o. */
    private val history = (0L..3L).map { i ->
        PurchaseLine(i + 1, today.minusDays(7 + i * 7), "Iogurte natural", Normalizer.normalize("Iogurte natural"), 1.0, 99)
    }

    private val pantryItems = listOf(pantry(1, "Leite meio gordo 1L"), pantry(2, "Pão de forma"), pantry(3, "Leite de soja"))
    private val shoppingItems = listOf(shopping(10, "Bananas"), shopping(11, "Café moído"), shopping(12, "Banana-da-madeira", checked = true))

    @Test
    fun `despensa - cada separador tem a sua pesquisa`() {
        val state = PantryViewModel.buildState(pantryItems, shoppingItems, history, today, ingredientsQuery = "leite", shoppingQuery = "")
        assertEquals(listOf("Leite meio gordo 1L", "Leite de soja"), state.items.map { it.name })
        assertEquals(3, state.shopping.size) // a pesquisa dos Ingredientes não mexe na Lista de compras
    }

    @Test
    fun `lista de compras - filtra os produtos por comprar e os ja comprados`() {
        val state = PantryViewModel.buildState(pantryItems, shoppingItems, history, today, shoppingQuery = "banana")
        assertEquals(listOf("Bananas", "Banana-da-madeira"), state.shopping.map { it.name })
        assertEquals(3, state.items.size)
        assertEquals("banana", state.shoppingQuery)
    }

    @Test
    fun `lista de compras - a pesquisa tambem filtra as sugestoes automaticas`() {
        assertEquals(listOf("Iogurte natural"), PantryViewModel.buildState(emptyList(), emptyList(), history, today).suggestions.map { it.name })
        assertEquals(listOf("Iogurte natural"), PantryViewModel.buildState(emptyList(), emptyList(), history, today, shoppingQuery = "iog").suggestions.map { it.name })
        assertEquals(emptyList<String>(), PantryViewModel.buildState(emptyList(), emptyList(), history, today, shoppingQuery = "cafe").suggestions.map { it.name })
    }
}
