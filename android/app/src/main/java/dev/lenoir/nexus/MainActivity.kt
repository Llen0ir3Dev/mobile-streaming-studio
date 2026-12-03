package dev.lenoir.nexus

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import dev.lenoir.nexus.databinding.ActivityMainBinding
import dev.lenoir.nexus.stream.StreamingService
import dev.lenoir.nexus.utils.PermissionsManager
import dev.lenoir.nexus.utils.showDialog
import dev.lenoir.nexus.utils.toast
import io.github.thibaultbee.streampack.core.elements.sources.video.camera.extensions.defaultCameraId
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels {
        MainViewModelFactory(this.application)
    }

    private val streamerRequiredPermissions =
        listOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )

    /**
     * A minimalist permission manager
     */
    @SuppressLint("MissingPermission")
    private val permissionsManager = PermissionsManager(
        this,
        streamerRequiredPermissions,
        onAllGranted = { onPermissionsGranted() },
        onShowPermissionRationale = { permissions, onRequiredPermissionLastTime ->
            showDialog(
                title = "Permissions denied",
                message = "Explain why you need to grant $permissions permissions to stream",
                positiveButtonText = R.string.accept,
                onPositiveButtonClick = { onRequiredPermissionLastTime() },
                negativeButtonText = R.string.denied
            )
        },
        onDenied = {
            showDialog(
                "Permissions denied",
                "You need to grant all permissions to stream",
                positiveButtonText = 0,
                negativeButtonText = 0
            )
        })

    private val requestLocalNetworkPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                beginStream()
            } else {
                binding.liveButton.isChecked = false
                toast("Local network permission denied")
            }
        }

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Notifications are optional: denial must never block a live.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        bindProperties()
    }

    private fun bindProperties() {
        setupStudioShell()

        binding.settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.liveButton.setOnCheckedChangeListener { view, isChecked ->
            if (view.isPressed) {
                if (isChecked) {
                    lifecycleScope.launch {
                        if (!hasStreamerPermissions()) {
                            binding.liveButton.isChecked = false
                            permissionsManager.requestPermissions()
                            return@launch
                        }
                        if (!viewModel.hasStreamTarget()) {
                            binding.liveButton.isChecked = false
                            toast("Configure a server URL before going live")
                            return@launch
                        }
                        if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) &&
                            viewModel.needsLocalNetworkPermission()
                        ) {
                            Log.i(TAG, "Local network permission is required for Android 37+")
                            requestLocalNetworkPermissionLauncher.launch(
                                Manifest.permission.ACCESS_LOCAL_NETWORK
                            )
                        } else {
                            beginStream()
                        }
                    }
                } else {
                    viewModel.stopStream()
                }
            }
        }

        // The streamer is application-scoped. Do not register StreamPack's
        // StreamerLifeCycleObserver: it stops capture in Activity.onPause.

        configureStreamer()

        viewModel.closedThrowableLiveData.observe(this) {
            Log.e(TAG, "Disconnect: $it")
            toast("Disconnect: ${it.message}")
        }

        viewModel.pendingConnectionFailedLiveData.observe(this) {
            Log.e(TAG, "Connection error: $it")
            toast("Connection error: ${it.message}")
        }

        viewModel.throwableLiveData.observe(this) {
            Log.e(TAG, "Error: $it")
            toast("Error: ${it.message}")
        }

        viewModel.isStreamingLiveData.observe(this) { isStreaming ->
            if (isStreaming) {
                lockOrientation()
            } else {
                unlockOrientation()
            }
            binding.liveButton.isChecked =
                isStreaming || viewModel.isTryingConnectionLiveData.value == true
            updateLiveStatus(isStreaming)
        }

        viewModel.isTryingConnectionLiveData.observe(this) { isWaitingForConnection ->
            binding.liveButton.isChecked =
                isWaitingForConnection || viewModel.isStreamingLiveData.value == true
        }

        viewModel.micMutedLiveData.observe(this) { muted ->
            binding.sourceMicrophoneSwitch.isChecked = !muted
            binding.microphoneMuteSwitch.isChecked = !muted
        }

        viewModel.cameraMutedLiveData.observe(this) { muted ->
            binding.previewVisibilitySwitch.isChecked = !muted
            binding.preview.visibility = if (muted) View.INVISIBLE else View.VISIBLE
        }

        viewModel.streamTargetLiveData.observe(this) { target ->
            binding.streamTarget.text = getString(R.string.target_format, target)
        }
    }

    /** Starts the foreground service before opening the live transport. */
    private fun beginStream() {
        try {
            StreamingService.start(this)
            viewModel.startStream()
        } catch (throwable: Throwable) {
            Log.e(TAG, "Unable to start the foreground streaming service", throwable)
            binding.liveButton.isChecked = false
            toast("Unable to start background live: ${throwable.message}")
        }
    }

    private fun hasStreamerPermissions(): Boolean = streamerRequiredPermissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Wires the studio shell: mode switch, navigation rail and contextual panels. */
    private fun setupStudioShell() {
        binding.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                applyMode(checkedId == R.id.modeAdvanced)
            }
        }
        binding.modeGroup.check(R.id.modeSimple)

        binding.closePanelButton.setOnClickListener {
            binding.modeGroup.check(R.id.modeSimple)
        }

        binding.navCamera.setOnClickListener {
            selectNav(binding.navCamera)
            toast(getString(R.string.mode_camera_active))
        }
        binding.navScreen.setOnClickListener {
            selectNav(binding.navScreen)
            toast(getString(R.string.mode_screen_soon))
        }
        binding.navAvatar.setOnClickListener {
            selectNav(binding.navAvatar)
            toast(getString(R.string.mode_avatar_soon))
        }
        binding.navScenes.setOnClickListener {
            binding.modeGroup.check(R.id.modeAdvanced)
            showPanel(Panel.SCENES)
        }
        binding.navSources.setOnClickListener {
            binding.modeGroup.check(R.id.modeAdvanced)
            showPanel(Panel.SOURCES)
        }
        binding.navAudio.setOnClickListener {
            binding.modeGroup.check(R.id.modeAdvanced)
            showPanel(Panel.AUDIO)
        }

        binding.addSceneButton.setOnClickListener { toast(getString(R.string.scenes_soon)) }
        binding.sceneOneButton.setOnClickListener { toast(getString(R.string.scenes_soon)) }

        binding.previewVisibilitySwitch.setOnCheckedChangeListener { view, isChecked ->
            if (view.isPressed) {
                viewModel.setCameraMuted(!isChecked)
            }
        }
        binding.sourceMicrophoneSwitch.setOnCheckedChangeListener { view, isChecked ->
            if (view.isPressed) {
                viewModel.setMicMuted(!isChecked)
            }
        }
        binding.microphoneMuteSwitch.setOnCheckedChangeListener { view, isChecked ->
            if (view.isPressed) {
                viewModel.setMicMuted(!isChecked)
            }
        }

        currentPanel = Panel.SOURCES
        selectNav(binding.navCamera)
    }

    private fun applyMode(advanced: Boolean) {
        binding.contextPanel.visibility = if (advanced) View.VISIBLE else View.GONE
        binding.sceneSelector.visibility = if (advanced) View.VISIBLE else View.GONE
        selectNav(if (advanced) navForPanel(currentPanel) else binding.navCamera)
    }

    private fun showPanel(panel: Panel) {
        currentPanel = panel
        binding.sourcesPanel.visibility = if (panel == Panel.SOURCES) View.VISIBLE else View.GONE
        binding.audioPanel.visibility = if (panel == Panel.AUDIO) View.VISIBLE else View.GONE
        binding.scenesPanel.visibility = if (panel == Panel.SCENES) View.VISIBLE else View.GONE

        binding.panelTitle.setText(
            when (panel) {
                Panel.SOURCES -> R.string.panel_sources
                Panel.AUDIO -> R.string.panel_audio
                Panel.SCENES -> R.string.panel_scenes
            }
        )

        selectNav(navForPanel(panel))
    }

    private fun navForPanel(panel: Panel): View = when (panel) {
        Panel.SOURCES -> binding.navSources
        Panel.AUDIO -> binding.navAudio
        Panel.SCENES -> binding.navScenes
    }

    private fun selectNav(selected: View) {
        listOf(
            binding.navCamera,
            binding.navScreen,
            binding.navAvatar,
            binding.navScenes,
            binding.navSources,
            binding.navAudio
        ).forEach { it.isSelected = it === selected }
    }

    private fun updateLiveStatus(isStreaming: Boolean) {
        val color = ContextCompat.getColor(
            this,
            if (isStreaming) R.color.veyra_live else R.color.veyra_accent
        )
        binding.statusDot.backgroundTintList = ColorStateList.valueOf(color)
        binding.statusText.setTextColor(color)
        binding.statusText.setText(if (isStreaming) R.string.status_live else R.string.status_ready)
        binding.liveLabel.setText(if (isStreaming) R.string.on_air else R.string.go_live)
    }

    private fun lockOrientation() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
    }

    private fun unlockOrientation() {
        requestedOrientation = ApplicationConstants.supportedOrientation
    }

    override fun onStart() {
        super.onStart()
        permissionsManager.requestPermissions()
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    private fun onPermissionsGranted() {
        requestNotificationPermissionIfNeeded()
        setAVSource()
        setStreamerView()
    }

    @RequiresPermission(allOf = [Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO])
    private fun setAVSource() {
        viewModel.setAudioSource()
        viewModel.setCameraId(defaultCameraId)
    }

    private fun setStreamerView() {
        lifecycleScope.launch {
            binding.preview.setVideoSourceProvider(viewModel.streamer)
        }
    }

    @SuppressLint("MissingPermission")
    private fun configureStreamer() {
        viewModel.setAudioConfig()
        viewModel.setVideoConfig()
    }

    private fun toast(message: String) {
        runOnUiThread { applicationContext.toast(message) }
    }

    companion object {
        private const val TAG = "MainActivity"
    }

    private enum class Panel { SCENES, SOURCES, AUDIO }

    private var currentPanel = Panel.SOURCES
}
