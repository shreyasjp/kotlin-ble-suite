package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors

import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattCharacteristicProperty

open class GattError() : Throwable()

class BluetoothPermissionNotGranted(
    override val message: String = "Bluetooth permission not granted."
): GattError()

class BluetoothNotEnabled(
    override val message: String = "Bluetooth not enabled."
): GattError()

class BluetoothLeNotSupported(
    override val message: String = "Bluetooth Low Energy not supported by device."
): GattError()

class BluetoothHardwareNotAvailable(
    override val message: String = "Bluetooth hardware not available on device."
): GattError()

class DeviceNotConnected(
    override val message: String = "Device is not connected."
): GattError()

class CharacteristicPropertyNotSupported(
    val serviceUuid: String,
    val characteristicUuid: String,
    val property: GattCharacteristicProperty,
    override val message: String = "The characteristic $serviceUuid :: $characteristicUuid does not support ${property.name}"
): GattError()

class CentralNotifyEnableFailed(
    val serviceUuid: String,
    val characteristicUuid: String,
    override val message: String = "The Android device failed to enable NOTIFY for $serviceUuid :: $characteristicUuid"
): GattError()

class PeripheralNotifyEnableFailed(
    val serviceUuid: String,
    val characteristicUuid: String,
    override val message: String = "The peripheral failed to enable NOTIFY for $serviceUuid :: $characteristicUuid"
): GattError()
