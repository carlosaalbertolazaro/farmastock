package com.example.appcrud.features.notifications.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcrud.core.storage.AppNotificationDao
import com.example.appcrud.core.storage.AppNotificationEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationDao: AppNotificationDao,
) : ViewModel() {
    val notifications: StateFlow<List<AppNotificationEntity>> = notificationDao
        .observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun markRead(id: String) {
        viewModelScope.launch { notificationDao.markRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch { notificationDao.markAllRead() }
    }
}
