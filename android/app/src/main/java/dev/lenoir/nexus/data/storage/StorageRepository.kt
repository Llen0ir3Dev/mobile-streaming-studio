package dev.lenoir.nexus.data.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class StorageRepository {
    private val _urlStringFlow = MutableStateFlow("rtmp://my.server.url:1935/app/streamKey")
    val urlStringFlow: StateFlow<String> = _urlStringFlow.asStateFlow()
}
