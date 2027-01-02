package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MinimalIntentRouter
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.CommandPhraseTestCard
import com.gust4av033.appcopilotomoto.presentation.components.ExpandableSectionCard
import com.gust4av033.appcopilotomoto.presentation.components.GlassChip
import com.gust4av033.appcopilotomoto.presentation.components.GlassSearchField
import com.gust4av033.appcopilotomoto.presentation.components.NoticeTone
import com.gust4av033.appcopilotomoto.presentation.components.PendingAppCard
import com.gust4av033.appcopilotomoto.presentation.components.SectionCard
import com.gust4av033.appcopilotomoto.presentation.components.StatusPill
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText

private enum class CommandsFilter { ALL, MUSIC, TRIP, CHAT, NAVIGATION }

fun LazyListScope.CommandsScreen(state: CopilotUiState, actions: CopilotActions) {
    item(key = "commands_body") { CommandsBody(state, actions) }
}

@Composable
private fun CommandsBody(state: CopilotUiState, actions: CopilotActions) {
    var filterName by rememberSaveable { mutableStateOf(CommandsFilter.ALL.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var visibleCount by rememberSaveable(query) { mutableStateOf(20) }
    val filter = runCatching { CommandsFilter.valueOf(filterName) }.getOrDefault(CommandsFilter.ALL)
    val matches = remember(query, state.appCommands) {
        val normalized = MinimalIntentRouter.normalize(query)
        state.appCommands.filter { MinimalIntentRouter.normalize(it).contains(normalized) }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.pendingAppName != null) PendingAppCard(state, actions)
        SectionCard(stringResource(R.string.commands_assistant_state)) {
            StatusPill(
                stringResource(when {
                    state.restoringAudio -> R.string.commands_state_restoring
                    state.listening -> R.string.commands_state_listening
                    state.tripActive -> R.string.commands_state_active
                    else -> R.string.commands_state_idle
                }),
                tone = when {
                    state.restoringAudio -> NoticeTone.WARNING
                    state.listening || state.tripActive -> NoticeTone.SUCCESS
                    else -> NoticeTone.INFO
                })
            SupportingText(if (state.buttonMode) stringResource(R.string.commands_button_intro)
                else stringResource(R.string.commands_voice_intro, state.phraseLabel))
            SupportingText(stringResource(R.string.waze_screen_command))
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CommandsFilter.entries.forEach { option ->
                GlassChip(filterLabel(option), selected = filter == option,
                    onClick = { filterName = option.name })
            }
        }
        if (filter == CommandsFilter.ALL || filter == CommandsFilter.MUSIC) {
            ExpandableSectionCard(stringResource(R.string.command_group_music)) {
                Text(stringResource(R.string.commands_music))
                Text(stringResource(R.string.commands_volume))
            }
        }
        if (filter == CommandsFilter.ALL || filter == CommandsFilter.TRIP) {
            ExpandableSectionCard(stringResource(R.string.command_group_trip)) {
                Text(stringResource(R.string.commands_modes))
                SupportingText(stringResource(R.string.mode_switch_hint))
                Text(stringResource(R.string.commands_cancel))
                SupportingText(stringResource(R.string.commands_stop))
                SupportingText(stringResource(R.string.commands_battery_follow_up))
                SupportingText(stringResource(R.string.commands_route_follow_up))
                if (com.gust4av033.appcopilotomoto.BuildConfig.BUILD_TYPE == "fieldTest")
                    SupportingText(stringResource(R.string.route_copilot_command))
            }
        }
        if (filter == CommandsFilter.ALL || filter == CommandsFilter.CHAT) {
            ExpandableSectionCard(stringResource(R.string.command_group_chat)) {
                Text(stringResource(R.string.commands_chat_draft))
                SupportingText(stringResource(R.string.chat_draft_pending_hint))
                Text(stringResource(R.string.commands_call))
                SupportingText(stringResource(R.string.commands_call_recovery))
                SupportingText(stringResource(R.string.commands_incoming_calls))
            }
        }
        if (filter == CommandsFilter.ALL || filter == CommandsFilter.NAVIGATION) {
            ExpandableSectionCard(stringResource(R.string.command_group_navigation)) {
                SupportingText(if (state.appCatalogLoading) stringResource(R.string.catalog_loading)
                else stringResource(if (state.navigationAvailable) R.string.navigation_ready else R.string.navigation_missing,
                    state.navigationProvider.label))
                Text(stringResource(R.string.navigation_commands))
                SupportingText(stringResource(R.string.commands_local_route_questions))
                SupportingText(stringResource(R.string.navigation_request_command))
                SupportingText(stringResource(R.string.navigation_search_hint))
                SupportingText(stringResource(R.string.navigation_confirmation))
                SupportingText(stringResource(if (state.navigationProvider == com.gust4av033.appcopilotomoto.NavigationApp.WAZE)
                    R.string.navigation_scope else R.string.navigation_maps_scope))
            }
        }
        if (filter == CommandsFilter.ALL) {
            ExpandableSectionCard(stringResource(R.string.command_group_apps)) {
                Text(stringResource(R.string.commands_apps))
            }
        }
        if (state.developerEnabled) CommandPhraseTestCard()
        AppCatalogCard(state, actions, query, onQueryChange = { query = it; visibleCount = 20 },
            matches = matches, visibleCount = visibleCount,
            onMore = { visibleCount += 20 })
    }
}

@Composable
private fun filterLabel(filter: CommandsFilter): String = stringResource(when (filter) {
    CommandsFilter.ALL -> R.string.commands_filter_all
    CommandsFilter.MUSIC -> R.string.commands_filter_music
    CommandsFilter.TRIP -> R.string.commands_filter_trip
    CommandsFilter.CHAT -> R.string.commands_filter_chat
    CommandsFilter.NAVIGATION -> R.string.commands_filter_nav
})

@Composable
private fun AppCatalogCard(
    state: CopilotUiState,
    actions: CopilotActions,
    query: String,
    onQueryChange: (String) -> Unit,
    matches: List<String>,
    visibleCount: Int,
    onMore: () -> Unit
) {
    SectionCard(stringResource(R.string.tests_apps_title)) {
        if (state.appCatalogLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            SupportingText(stringResource(R.string.catalog_loading))
        } else SupportingText(stringResource(R.string.integrations_apps, state.appCommands.size))
        SupportingText(stringResource(R.string.commands_apps_catalog_hint))
        ActionButton(stringResource(R.string.tests_apps_refresh), enabled = !state.appCatalogLoading,
            onClick = actions.onRefreshApps)
        GlassSearchField(value = query, onValueChange = { onQueryChange(it.take(100)) },
            label = stringResource(R.string.commands_apps_search))
        SupportingText(stringResource(R.string.commands_apps_count, matches.size))
        if (matches.isEmpty() && !state.appCatalogLoading) SupportingText(stringResource(if (state.appCommands.isEmpty())
            R.string.commands_apps_empty else R.string.commands_apps_no_match))
        matches.take(visibleCount).forEach {
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        if (matches.size > visibleCount) TextButton(onClick = onMore) {
            Text(stringResource(R.string.commands_apps_more))
        }
    }
}
