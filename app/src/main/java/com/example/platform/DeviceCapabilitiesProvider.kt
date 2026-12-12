package com.example.platform

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.InputDevice
import com.example.model.ControllerInfo
import com.example.model.DeviceCapabilities
import kotlin.math.roundToInt

class DeviceCapabilitiesProvider(context: Context) {

    private val appContext = context.applicationContext
    private val displayManager =
        appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val inputManager =
        appContext.getSystemService(Context.INPUT_SERVICE) as? InputManager

    fun readSnapshot(): DeviceCapabilities {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeMode = display?.mode
        val supportedModes = display?.supportedModes.orEmpty()

        val physicalWidth =
            supportedModes.maxOfOrNull { it.physicalWidth } ?: activeMode?.physicalWidth ?: 1080
        val physicalHeight =
            supportedModes.maxOfOrNull { it.physicalHeight } ?: activeMode?.physicalHeight ?: 2400
        val currentHz = activeMode?.refreshRate?.roundToInt() ?: 60
        val maxHz =
            supportedModes.maxOfOrNull { it.refreshRate.roundToInt() }?.coerceAtLeast(currentHz)
                ?: currentHz

        return DeviceCapabilities(
            physicalWidth = physicalWidth,
            physicalHeight = physicalHeight,
            currentRefreshRateHz = currentHz,
            maxRefreshRateHz = maxHz,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abiList = Build.SUPPORTED_ABIS.toList(),
            connectedControllers = readConnectedControllers(),
        )
    }

    fun readConnectedControllers(): List<ControllerInfo> {
        val manager = inputManager ?: return emptyList()
        return manager.inputDeviceIds.toList().mapNotNull { deviceId ->
            val device = manager.getInputDevice(deviceId) ?: return@mapNotNull null
            if (isGameController(device)) {
                ControllerInfo(
                    id = device.id,
                    name = device.name ?: "Game Controller",
                    vendorId = device.vendorId,
                    productId = device.productId,
                )
            } else {
                null
            }
        }
    }

    fun registerControllerListener(onChanged: (List<ControllerInfo>) -> Unit): () -> Unit {
        val manager = inputManager ?: return {}
        val listener =
            object : InputManager.InputDeviceListener {
                override fun onInputDeviceAdded(deviceId: Int) =
                    onChanged(readConnectedControllers())

                override fun onInputDeviceRemoved(deviceId: Int) =
                    onChanged(readConnectedControllers())

                override fun onInputDeviceChanged(deviceId: Int) =
                    onChanged(readConnectedControllers())
            }
        manager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        return { manager.unregisterInputDeviceListener(listener) }
    }

    companion object {
        fun isGameController(device: InputDevice): Boolean {
            if (device.isVirtual) return false
            val sources = device.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val isJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            return isGamepad || isJoystick
        }
    }
}
