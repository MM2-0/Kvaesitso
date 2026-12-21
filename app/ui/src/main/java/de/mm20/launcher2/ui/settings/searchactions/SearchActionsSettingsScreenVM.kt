package de.mm20.launcher2.ui.settings.searchactions

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.mm20.launcher2.searchactions.SearchActionService
import de.mm20.launcher2.searchactions.builders.CustomizableSearchActionBuilder
import de.mm20.launcher2.searchactions.builders.SearchActionBuilder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SearchActionsSettingsScreenVM : ViewModel(), KoinComponent {
    private val searchActionService: SearchActionService by inject()

    val searchActions = searchActionService
        .getSearchActionBuilders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val disabledActions = searchActionService
        .getDisabledActionBuilders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    fun addAction(searchAction: SearchActionBuilder) {
        searchActionService.updateSearchActionBuilders { actions ->
            actions.filter { it.key != searchAction.key } + searchAction
        }
        showCreateDialog.value = false
    }

    fun removeAction(searchAction: SearchActionBuilder) {
        searchActionService.updateSearchActionBuilders { actions ->
            actions.filter { it.key != searchAction.key }
        }
        showEditDialogFor.value = null
    }

    fun updateAction(old: SearchActionBuilder, new: SearchActionBuilder) {
        searchActionService.updateSearchActionBuilders { actions ->
            actions.mapNotNull { if (it.key == old.key) new else if (it.key == new.key) null else it }
        }
        showEditDialogFor.value = null
    }

    fun moveItem(key: String, toIndex: Int) {
        searchActionService.updateSearchActionBuilders { actions ->
            val fromIndex = actions.indexOfFirst { it.key == key }
            if (fromIndex !in actions.indices || toIndex !in actions.indices) {
                return@updateSearchActionBuilders actions
            }
            actions.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        }
    }

    val showEditDialogFor = mutableStateOf<CustomizableSearchActionBuilder?>(null)
    val showCreateDialog = mutableStateOf(false)

    fun editAction(action: CustomizableSearchActionBuilder) {
        showEditDialogFor.value = action
    }

    fun createAction() {
        showCreateDialog.value = true
    }

    fun dismissDialogs() {
        showCreateDialog.value = false
        showEditDialogFor.value = null
    }
}