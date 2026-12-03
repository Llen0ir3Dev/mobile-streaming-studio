package dev.lenoir.nexus

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import dev.lenoir.nexus.data.rotation.RotationRepository
import dev.lenoir.nexus.data.storage.StorageRepository

/**
 * Constructs the studio ViewModel around the process-wide [StreamSession].
 */
class MainViewModelFactory(private val application: Application) :
    ViewModelProvider.Factory {
    private val rotationRepository = RotationRepository.getInstance(application)
    private val storageRepository = StorageRepository(application)

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            val veyraApplication = application as VeyraApplication
            return MainViewModel(
                storageRepository,
                rotationRepository,
                veyraApplication.streamSession
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
