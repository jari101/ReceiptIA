package pt.receiptai.ui.importreview

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import pt.receiptai.AppContainer
import pt.receiptai.data.db.ShoppingItemEntity
import pt.receiptai.domain.ItemSuggestion
import pt.receiptai.domain.Normalizer
import pt.receiptai.domain.PurchaseLine
import pt.receiptai.domain.ReceiptSource
import pt.receiptai.parser.ParsedItem
import pt.receiptai.parser.ParsedReceipt
import pt.receiptai.ui.components.HistorySuggestionsTag
import pt.receiptai.ui.pantry.NewShoppingItemTag
import pt.receiptai.ui.pantry.PantryScreen
import pt.receiptai.ui.pantry.PantryViewModel
import pt.receiptai.ui.theme.ReceiptAiTheme
import java.time.LocalDate

/** As sugestões do histórico ao escrever um produto à mão (Rever recibo e Lista de compras). */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class HistorySuggestionsTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 11, 26)
    private lateinit var container: AppContainer

    @Before
    fun setUp(): Unit = runBlocking {
        container = AppContainer(ApplicationProvider.getApplicationContext()) { today }
        // Uma compra antiga: é o "histórico" onde a app vai procurar.
        container.receipts.saveParsed(
            listOf(ParsedReceipt("Mercado", today.minusDays(4), listOf(ParsedItem("Leite meio gordo 1L", 1.0, 89, 89)))),
            ReceiptSource.EXEMPLO,
        )
    }

    /** Um recibo escrito à mão com 1 produto vazio. */
    private fun manualReceipt(): ImportViewModel = ImportViewModel(container).apply {
        startManual()
        addItem(0)
    }

    private fun ImportViewModel.firstItem(): DraftItem = (state.value as ImportUiState.Review).drafts[0].items[0]

    @Test
    fun `no recibo, tocar numa sugestao preenche o nome e o ultimo preco`() {
        val vm = manualReceipt()
        compose.setContent {
            ReceiptAiTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                (state as? ImportUiState.Review)?.let { ReviewScreen(it, vm) }
            }
        }

        compose.onNodeWithText("Produto").performClick()
        compose.onNodeWithText("Produto").performTextInput("lei")
        // O catálogo vem da base de dados (noutra thread): esperamos que a lista apareça.
        compose.waitUntilAtLeastOneExists(hasTestTag(HistorySuggestionsTag), 5_000)

        compose.onNodeWithText("Leite meio gordo 1L").performClick()
        compose.waitForIdle()

        assertEquals("Leite meio gordo 1L", vm.firstItem().name)
        assertEquals("0,89", vm.firstItem().price)
        // Depois de escolher, a lista fecha.
        compose.onNodeWithTag(HistorySuggestionsTag).assertDoesNotExist()
    }

    private val leite = ItemSuggestion("Leite meio gordo 1L", "leite meio gordo", 89, today.minusDays(4), 3)

    @Test
    fun `o preco usa a quantidade escrita`() {
        val vm = manualReceipt()
        val key = vm.firstItem().key
        vm.updateItem(0, key) { it.copy(quantity = "2") }
        vm.pickSuggestion(0, key, leite)
        assertEquals("1,78", vm.firstItem().price)
    }

    @Test
    fun `um preco ja escrito (ou lido do recibo) nao e apagado`() {
        val vm = manualReceipt()
        val key = vm.firstItem().key
        vm.updateItem(0, key) { it.copy(name = "LEIT M GORD", price = "0,95") }
        vm.pickSuggestion(0, key, leite)
        assertEquals("Leite meio gordo 1L", vm.firstItem().name) // o nome é corrigido
        assertEquals("0,95", vm.firstItem().price) // o preço do recibo fica
    }

    private fun line(name: String) = PurchaseLine(1, today.minusDays(4), name, Normalizer.normalize(name), 1.0, 100)

    @Test
    fun `na lista de compras, o que ja esta na lista nao e sugerido`() {
        val state = PantryViewModel.buildState(
            pantry = emptyList(),
            shopping = listOf(ShoppingItemEntity(name = "Leite meio gordo", normalizedName = Normalizer.normalize("Leite meio gordo"))),
            history = listOf(line("Leite meio gordo 1L"), line("Leite achocolatado")),
            today = today,
        )
        assertEquals(listOf("Leite achocolatado"), state.catalog.map { it.name })
    }

    @Test
    fun `na lista de compras, tocar numa sugestao escreve o nome no campo`() {
        val state = PantryViewModel.buildState(emptyList(), emptyList(), listOf(line("Leite meio gordo 1L")), today)
        compose.setContent { ReceiptAiTheme { PantryScreen(state, initialTab = 1) } }

        val field = hasTestTag(NewShoppingItemTag) // o "Novo produto" (a barra de pesquisa também é um campo de texto)
        compose.onNode(field).performClick()
        compose.onNode(field).performTextInput("lei")
        compose.onNodeWithTag(HistorySuggestionsTag).assertExists()

        compose.onNodeWithText("Leite meio gordo 1L").performClick()
        compose.onNode(field and hasText("Leite meio gordo 1L")).assertExists()
        compose.onNodeWithTag(HistorySuggestionsTag).assertDoesNotExist()
    }
}
