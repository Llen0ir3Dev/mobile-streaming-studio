package dev.lenoir.nexus

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import dev.lenoir.nexus.data.settings.StreamProtocol
import dev.lenoir.nexus.data.settings.StreamSettings
import dev.lenoir.nexus.data.storage.StorageRepository
import dev.lenoir.nexus.databinding.ActivitySettingsBinding

/**
 * Lets the user configure and persist the streaming destination.
 */
class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var storageRepository: StorageRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storageRepository = StorageRepository(this)

        binding.protocolSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            StreamProtocol.values().map { it.name }
        )
        binding.protocolSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    updateProtocolFields(StreamProtocol.values()[position])
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }

        populate(storageRepository.settingsFlow.value)

        binding.saveButton.setOnClickListener { save() }
        binding.cancelButton.setOnClickListener { finish() }
    }

    private fun populate(settings: StreamSettings) {
        binding.protocolSpinner.setSelection(settings.protocol.ordinal)
        binding.serverUrlInput.setText(settings.serverUrl)
        binding.streamKeyInput.setText(settings.streamKey)
        binding.srtStreamIdInput.setText(settings.srtStreamId)
        binding.srtPassphraseInput.setText(settings.srtPassphrase)
        updateProtocolFields(settings.protocol)
    }

    private fun updateProtocolFields(protocol: StreamProtocol) {
        val isSrt = protocol == StreamProtocol.SRT
        binding.streamKeyLayout.visibility = if (isSrt) View.GONE else View.VISIBLE
        binding.srtGroup.visibility = if (isSrt) View.VISIBLE else View.GONE
    }

    private fun save() {
        val serverUrl = binding.serverUrlInput.text?.toString()?.trim().orEmpty()
        if (serverUrl.isEmpty()) {
            binding.serverUrlLayout.error = getString(R.string.settings_server_url_required)
            return
        }
        binding.serverUrlLayout.error = null

        val protocol = StreamProtocol.values()[binding.protocolSpinner.selectedItemPosition]
        val settings = StreamSettings(
            protocol = protocol,
            serverUrl = serverUrl,
            streamKey = binding.streamKeyInput.text?.toString()?.trim().orEmpty(),
            srtStreamId = binding.srtStreamIdInput.text?.toString()?.trim().orEmpty(),
            srtPassphrase = binding.srtPassphraseInput.text?.toString()?.trim().orEmpty()
        )
        storageRepository.save(settings)
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        finish()
    }
}
