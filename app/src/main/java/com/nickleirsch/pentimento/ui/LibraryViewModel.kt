package com.nickleirsch.pentimento.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickleirsch.pentimento.data.Poem
import com.nickleirsch.pentimento.data.PoemRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val repository: PoemRepository) : ViewModel() {

    val poems: StateFlow<List<Poem>> = repository.observePoems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun onQueryChanged(value: String) {
        _query.value = value
    }

    fun visiblePoems(all: List<Poem>, query: String): List<Poem> {
        if (query.isBlank()) return all
        val needle = query.trim().lowercase()
        return all.filter {
            it.title.lowercase().contains(needle) || it.text.lowercase().contains(needle)
        }
    }

    fun create(onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(repository.createPoem()) }
    }

    fun delete(poem: Poem) {
        viewModelScope.launch { repository.deletePoem(poem.id) }
    }
}
