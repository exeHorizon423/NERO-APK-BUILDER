package com.nero.apkbuilder.ui.screens.intro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class IntroViewModel : ViewModel() {

    private val _readyToProceed = MutableStateFlow(false)
    val readyToProceed: StateFlow<Boolean> = _readyToProceed.asStateFlow()

    init {
        viewModelScope.launch {
            delay(4200L) // duration of the bigger, more epic cinematic particle + wordmark intro
            _readyToProceed.value = true
        }
    }

    fun skip() {
        _readyToProceed.value = true
    }
}
