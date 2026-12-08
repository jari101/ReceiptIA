package pt.receiptai.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import pt.receiptai.ui.components.SearchFieldTag
import pt.receiptai.ui.pantry.PantryActions
import pt.receiptai.ui.pantry.PantryScreen
import pt.receiptai.ui.pantry.PantryUiState
import pt.receiptai.ui.recipes.RecipesScreen
import pt.receiptai.ui.recipes.RecipesUiState
import pt.receiptai.ui.theme.ReceiptAiTheme

/** As barras de pesquisa no ecrã: escrever, limpar com o ✕ e a mensagem "Sem resultados". */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class SearchBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `receitas - escrever na barra envia o texto ao ViewModel`() {
        var typed: String? = null
        compose.setContent {
            ReceiptAiTheme { RecipesScreen(RecipesUiState(loading = false), {}, {}, {}, {}, {}, {}, {}, onQuery = { typed = it }) }
        }
        compose.onNodeWithTag(SearchFieldTag).performTextInput("frango")
        assertEquals("frango", typed)
    }

    @Test
    fun `receitas - sem resultados mostra o que escreveste`() {
        compose.setContent { ReceiptAiTheme { RecipesScreen(RecipesUiState(loading = false, query = "lagosta"), {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNodeWithText("Sem resultados").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma receita encontrada para «lagosta». Experimenta outra palavra ou tira alguns filtros.").assertIsDisplayed()
    }

    @Test
    fun `ingredientes - escrever usa a pesquisa dos ingredientes`() {
        var ingredients: String? = null
        var shopping: String? = null
        val actions = PantryActions(onIngredientsQuery = { ingredients = it }, onShoppingQuery = { shopping = it })
        compose.setContent { ReceiptAiTheme { PantryScreen(PantryUiState(loading = false), initialTab = 0, actions = actions) } }
        compose.onNodeWithTag(SearchFieldTag).performTextInput("leite")
        assertEquals("leite", ingredients)
        assertEquals(null, shopping) // a pesquisa da Lista de compras não mexe
    }

    @Test
    fun `ingredientes - sem resultados mostra o que escreveste`() {
        compose.setContent { ReceiptAiTheme { PantryScreen(PantryUiState(loading = false, ingredientsQuery = "lagosta"), initialTab = 0) } }
        compose.onNodeWithText("Sem resultados").assertIsDisplayed()
        compose.onNodeWithText("Nenhum ingrediente da despensa tem «lagosta» no nome.").assertIsDisplayed()
    }

    @Test
    fun `lista de compras - sem resultados e o X limpa a pesquisa`() {
        var shopping: String? = null
        val state = PantryUiState(loading = false, shoppingQuery = "lagosta")
        compose.setContent {
            ReceiptAiTheme { PantryScreen(state, initialTab = 1, actions = PantryActions(onShoppingQuery = { shopping = it })) }
        }
        compose.onNodeWithText("Nenhum produto da lista tem «lagosta» no nome.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Limpar").performClick()
        assertEquals("", shopping)
    }
}
