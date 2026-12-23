package com.example.engine

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import com.example.data.model.HardwareDeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HardwareDeviceMonitor(context: Context) {
  private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
  private val _devices = MutableStateFlow<List<HardwareDeviceInfo>>(emptyList())
  val devices: StateFlow<List<HardwareDeviceInfo>> = _devices.asStateFlow()

  private var registered = false

  private val listener = object : InputManager.InputDeviceListener {
    override fun onInputDeviceAdded(deviceId: Int) = refresh()
    override fun onInputDeviceRemoved(deviceId: Int) = refresh()
    override fun onInputDeviceChanged(deviceId: Int) = refresh()
  }

  fun start() {
    if (!registered) {
      inputManager.registerInputDeviceListener(listener, null)
      registered = true
    }
    refresh()
  }

  fun stop() {
    if (registered) {
      runCatching { inputManager.unregisterInputDeviceListener(listener) }
      registered = false
    }
  }

  fun refresh() {
    val externalDevices = inputManager.inputDeviceIds
      .toList()
      .mapNotNull { id -> inputManager.getInputDevice(id) }
      .filter { device ->
        if (device.isVirtual) return@filter false
        val sources = device.sources
        val isKeyboard = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
          device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
          (sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE
        val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
          (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        isKeyboard || isMouse || isGamepad
      }
      .map { device ->
        val sources = device.sources
        HardwareDeviceInfo(
          deviceId = device.id,
          name = device.name.ifBlank { "External Input Device" },
          hasKeyboard = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
            device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC,
          hasMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (sources and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE,
          hasGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK,
          descriptor = device.descriptor.take(12)
        )
      }
    _devices.value = externalDevices
  }
}
