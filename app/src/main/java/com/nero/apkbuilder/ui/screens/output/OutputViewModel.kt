package com.nero.apkbuilder.ui.screens.output

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.local.BuildRecord
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OutputViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = ServiceLocator.database.buildRecordDao()

    val history: StateFlow<List<BuildRecord>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearHistory() {
        viewModelScope.launch { dao.clearAll() }
    }
}
