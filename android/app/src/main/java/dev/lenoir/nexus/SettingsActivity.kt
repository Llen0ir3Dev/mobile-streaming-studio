package dev.lenoir.nexus

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import dev.lenoir.nexus.data.settings.StreamProtocol
import dev.lenoir.nexus.data.settings.StreamSettings
import dev.lenoir.nexus.data.storage.StorageRepository
import dev.lenoir.nexus.databinding.ActivitySettingsBinding
import dev.lenoir.nexus.overlay.FloatingControlSettings
import dev.lenoir.nexus.overlay.FloatingControlSettingsRepository
import dev.lenoir.nexus.overlay.FloatingControlShape
import dev.lenoir.nexus.stream.StreamingService
import kotlin.math.roundToInt

/**
 * Lets the user configure and persist the streaming destination and floating
 * live control.
 */
class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var storageRepository: StorageRepository
    private lateinit var floatingControlRepository: FloatingControlSettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storageRepository = StorageRepository(this)
        floatingControlRepository = FloatingControlSettingsRepository(this)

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

        setupFloatingControls()
        populate(storageRepository.settingsFlow.value)
        populateFloatingControls(floatingControlRepository.load())

        binding.saveButton.setOnClickListener { save() }
        binding.cancelButton.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        refreshOverlayPermissionStatus()
    }

    private fun populate(settings: StreamSettings) {
        binding.protocolSpinner.setSelection(settings.protocol.ordinal)
        binding.serverUrlInput.setText(settings.serverUrl)
        binding.streamKeyInput.setText(settings.streamKey)
        binding.srtStreamIdInput.setText(settings.srtStreamId)
        binding.srtPassphraseInput.setText(settings.srtPassphrase)
        updateProtocolFields(settings.protocol)
    }

    private fun setupFloatingControls() {
        binding.floatingControlShapeSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            FloatingControlShape.values().map { getString(it.labelRes()) }
        )

        binding.floatingControlTransparencySeekBar.max = progressRange(
            FloatingControlSettings.MIN_ALPHA,
            FloatingControlSettings.MAX_ALPHA
        )
        binding.floatingControlSizeSeekBar.max = progressRange(
            FloatingControlSettings.MIN_SCALE,
            FloatingControlSettings.MAX_SCALE
        )

        val sliderListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateFloatingControlValueLabels()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
        binding.floatingControlTransparencySeekBar.setOnSeekBarChangeListener(sliderListener)
        binding.floatingControlSizeSeekBar.setOnSeekBarChangeListener(sliderListener)

        binding.floatingControlPermissionButton.setOnClickListener {
            openOverlayPermissionSettings()
        }
        binding.floatingControlResetPositionButton.setOnClickListener {
            floatingControlRepository.resetPosition()
            Toast.makeText(
                this,
                R.string.floating_control_position_reset,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun populateFloatingControls(settings: FloatingControlSettings) {
        binding.floatingControlEnabledSwitch.isChecked = settings.enabled
        binding.floatingControlTransparencySeekBar.progress = progressForValue(
            settings.alpha,
            binding.floatingControlTransparencySeekBar.max,
            FloatingControlSettings.MIN_ALPHA,
            FloatingControlSettings.MAX_ALPHA
        )
        binding.floatingControlSizeSeekBar.progress = progressForValue(
            settings.scale,
            binding.floatingControlSizeSeekBar.max,
            FloatingControlSettings.MIN_SCALE,
            FloatingControlSettings.MAX_SCALE
        )
        binding.floatingControlShapeSpinner.setSelection(settings.shape.ordinal)
        binding.floatingControlShowMicSwitch.isChecked = settings.showMic
        binding.floatingControlShowDurationSwitch.isChecked = settings.showDuration
        binding.floatingControlShowOpenAppSwitch.isChecked = settings.showOpenApp
        updateFloatingControlValueLabels()
    }

    private fun updateProtocolFields(protocol: StreamProtocol) {
        val isSrt = protocol == StreamProtocol.SRT
        binding.streamKeyLayout.visibility = if (isSrt) View.GONE else View.VISIBLE
        binding.srtGroup.visibility = if (isSrt) View.VISIBLE else View.GONE
    }

    private fun refreshOverlayPermissionStatus() {
        val granted = Settings.canDrawOverlays(this)
        val status = getString(
            if (granted) {
                R.string.floating_control_permission_granted
            } else {
                R.string.floating_control_permission_denied
            }
        )
        binding.floatingControlPermissionStatus.text =
            getString(R.string.floating_control_permission_status, status)
        binding.floatingControlPermissionButton.setText(
            if (granted) {
                R.string.floating_control_permission_manage
            } else {
                R.string.floating_control_permission_grant
            }
        )
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(
                    this,
                    R.string.floating_control_permission_unavailable,
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun updateFloatingControlValueLabels() {
        val alpha = valueForProgress(
            binding.floatingControlTransparencySeekBar.progress,
            binding.floatingControlTransparencySeekBar.max,
            FloatingControlSettings.MIN_ALPHA,
            FloatingControlSettings.MAX_ALPHA
        )
        val scale = valueForProgress(
            binding.floatingControlSizeSeekBar.progress,
            binding.floatingControlSizeSeekBar.max,
            FloatingControlSettings.MIN_SCALE,
            FloatingControlSettings.MAX_SCALE
        )
        val alphaPercent = (alpha * 100).roundToInt()
        val scalePercent = (scale * 100).roundToInt()

        binding.floatingControlTransparencyValue.text =
            getString(R.string.floating_control_percentage_value, alphaPercent)
        binding.floatingControlSizeValue.text =
            getString(R.string.floating_control_percentage_value, scalePercent)
        binding.floatingControlTransparencySeekBar.contentDescription = getString(
            R.string.floating_control_slider_content_description,
            getString(R.string.floating_control_transparency_label),
            alphaPercent
        )
        binding.floatingControlSizeSeekBar.contentDescription = getString(
            R.string.floating_control_slider_content_description,
            getString(R.string.floating_control_size_label),
            scalePercent
        )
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

        val currentFloatingSettings = floatingControlRepository.load()
        val shape = FloatingControlShape.values().getOrElse(
            binding.floatingControlShapeSpinner.selectedItemPosition
        ) {
            FloatingControlShape.ROUNDED
        }
        val floatingSettings = currentFloatingSettings.copy(
            enabled = binding.floatingControlEnabledSwitch.isChecked,
            alpha = valueForProgress(
                binding.floatingControlTransparencySeekBar.progress,
                binding.floatingControlTransparencySeekBar.max,
                FloatingControlSettings.MIN_ALPHA,
                FloatingControlSettings.MAX_ALPHA
            ).coerceIn(
                FloatingControlSettings.MIN_ALPHA,
                FloatingControlSettings.MAX_ALPHA
            ),
            scale = valueForProgress(
                binding.floatingControlSizeSeekBar.progress,
                binding.floatingControlSizeSeekBar.max,
                FloatingControlSettings.MIN_SCALE,
                FloatingControlSettings.MAX_SCALE
            ).coerceIn(
                FloatingControlSettings.MIN_SCALE,
                FloatingControlSettings.MAX_SCALE
            ),
            shape = shape,
            showMic = binding.floatingControlShowMicSwitch.isChecked,
            showDuration = binding.floatingControlShowDurationSwitch.isChecked,
            showOpenApp = binding.floatingControlShowOpenAppSwitch.isChecked
        )
        floatingControlRepository.save(floatingSettings)
        StreamingService.requestOverlayRefresh(this)

        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun FloatingControlShape.labelRes(): Int = when (this) {
        FloatingControlShape.CIRCLE -> R.string.floating_control_shape_circle
        FloatingControlShape.ROUNDED -> R.string.floating_control_shape_rounded
        FloatingControlShape.RECTANGLE -> R.string.floating_control_shape_rectangle
        FloatingControlShape.COMPACT -> R.string.floating_control_shape_compact
    }

    private fun progressRange(minimumValue: Float, maximumValue: Float): Int =
        ((maximumValue - minimumValue) * 100).roundToInt().coerceAtLeast(1)

    private fun progressForValue(
        value: Float,
        maxProgress: Int,
        minimumValue: Float,
        maximumValue: Float
    ): Int {
        val fraction = (value.coerceIn(minimumValue, maximumValue) - minimumValue) /
            (maximumValue - minimumValue)
        return (fraction * maxProgress).roundToInt().coerceIn(0, maxProgress)
    }

    private fun valueForProgress(
        progress: Int,
        maxProgress: Int,
        minimumValue: Float,
        maximumValue: Float
    ): Float {
        val fraction = progress.coerceIn(0, maxProgress).toFloat() / maxProgress
        return (minimumValue + (maximumValue - minimumValue) * fraction)
            .coerceIn(minimumValue, maximumValue)
    }
}
