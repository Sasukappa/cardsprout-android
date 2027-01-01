package com.cardsprout.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(viewModel: AppViewModel, data: AppData, onExport: () -> Unit, onImport: () -> Unit) {
    ScrollingPage(title = stringResource(R.string.settings), onBack = { viewModel.goBack() }) {
        SettingsCard(stringResource(R.string.daily_goal)) {
            MutedText(stringResource(R.string.daily_goal_explanation))
            ChoiceChips(
                choices = dailyGoalChoices,
                selected = data.dailyGoal.targetPoints,
                label = { points -> points.toString() },
                onChoose = { points -> viewModel.chooseDailyGoal(points) }
            )
        }
        SettingsCard(stringResource(R.string.theme)) {
            ChoiceChips(
                choices = ThemeChoice.entries,
                selected = data.theme,
                label = { theme -> themeName(theme) },
                onChoose = { theme -> viewModel.chooseTheme(theme) }
            )
        }
        SettingsCard(stringResource(R.string.backup)) {
            MutedText(stringResource(R.string.backup_explanation))
            BackupButtons(viewModel.backupResult, onExport, onImport)
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun <Choice> ChoiceChips(
    choices: List<Choice>,
    selected: Choice,
    label: @Composable (Choice) -> String,
    onChoose: (Choice) -> Unit
) {
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { choice ->
            FilterChip(
                selected = choice == selected,
                onClick = { onChoose(choice) },
                label = { Text(label(choice)) },
                modifier = Modifier.semantics { role = Role.RadioButton },
                leadingIcon = {
                    AnimatedVisibility(choice == selected) {
                        Icon(painterResource(R.drawable.check), contentDescription = null, Modifier.size(18.dp))
                    }
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
private fun themeName(theme: ThemeChoice): String {
    return when (theme) {
        ThemeChoice.SYSTEM -> stringResource(R.string.theme_system)
        ThemeChoice.LIGHT -> stringResource(R.string.theme_light)
        ThemeChoice.DARK -> stringResource(R.string.theme_dark)
    }
}

@Composable
private fun ColumnScope.BackupButtons(result: BackupResult?, onExport: () -> Unit, onImport: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SecondaryButton(stringResource(R.string.export), onExport, Modifier.weight(1f))
        SecondaryButton(stringResource(R.string.import_file), onImport, Modifier.weight(1f))
    }
    AnimatedVisibility(result != null) {
        if (result != null) {
            Text(
                text = backupResultText(result),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun backupResultText(result: BackupResult): String {
    return when (result) {
        BackupResult.Exported -> stringResource(R.string.exported)
        BackupResult.ExportFailed -> stringResource(R.string.export_failed)
        is BackupResult.Imported -> stringResource(R.string.imported, result.decks, result.words)
        BackupResult.ImportFailed -> stringResource(R.string.import_failed)
    }
}
