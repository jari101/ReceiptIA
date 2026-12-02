package pt.receiptai.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pt.receiptai.R
import pt.receiptai.domain.ItemSuggestion
import pt.receiptai.domain.Money

/** Etiqueta para os testes encontrarem a lista. */
const val HistorySuggestionsTag = "historySuggestions"

/**
 * A lista verde que aparece por baixo de um campo enquanto escreves um produto:
 * os produtos que já compraste, do comprado há menos tempo para o mais antigo.
 * Se a lista estiver vazia, não desenha nada.
 */
@Composable
fun HistorySuggestions(
    suggestions: List<ItemSuggestion>,
    onPick: (ItemSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return

    // Com o teclado aberto, a lista pode nascer escondida por baixo dele:
    // pedimos ao ecrã para deslizar até ela ficar à vista.
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(suggestions.size) { requester.bringIntoView() }

    Surface(
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(requester).testTag(HistorySuggestionsTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            Text(
                stringResource(R.string.history_suggestions_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
            suggestions.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SuggestionRow(s, onClick = { onPick(s) })
            }
        }
    }
}

@Composable
private fun SuggestionRow(s: ItemSuggestion, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp) // tamanho mínimo para o dedo
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                Dates.full(s.lastDate) + " · " + pluralStringResource(R.plurals.times_bought, s.timesBought, s.timesBought),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(Money.format(s.lastUnitPriceCents), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
