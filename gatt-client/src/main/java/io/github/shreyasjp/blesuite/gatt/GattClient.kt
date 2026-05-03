package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.content.Context
import android.os.Build
import android.os.Handler
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.CentralNotifyEnableFailed
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.CharacteristicPropertyNotSupported
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.DeviceNotConnected
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.GattOperation
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattCharacteristicProperty
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattDeviceStatus
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattOperationType
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * GattClient wrapper for each GATT peripheral
 *
 * Provides suspend functions for each GATT operation
 *
 * Usage Instructions:
 * - Create a GattClient for each device you plan to interact with
 * - Use the suspend APIs for interacting with the peripheral
 */
class GattClient(
    private val context: Context,
    private val bluetoothDevice: BluetoothDevice,
) {
    companion object {
        private val CCCD_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
        private val ENABLE_NOTIFY_VALUE = byteArrayOf(0x0001.toByte())
        private val DISABLE_NOTIFY_VALUE = byteArrayOf(0x0000.toByte())
    }

    /**
     * The handle exposed by Android for the GATT peripheral
     * Provides access to every GATT operation
     */
    private var gattDevice: BluetoothGatt? = null

    private val operationDeferred: CompletableDeferred<Boolean>? = null

    /**
     * Current status of the GATT peripheral
     *
     * * _deviceStatus holds the private Flow
     * * deviceStatus exposes the status to consumers
     */
    private val _deviceStatus: MutableStateFlow<GattDeviceStatus> = MutableStateFlow(GattDeviceStatus.DISCONNECTED)
    public val deviceStatus: StateFlow<GattDeviceStatus> = _deviceStatus.asStateFlow()

    /**
     * Map to hold all notify flows
     *
     * * _notifyChannels holds the map of MutableStateFlow for each characteristic with the UUID as the key
     * * notifyChannels holds the converted StateFlow objects for each characteristic pubicly exposed
     */
    private var _notifyChannels: MutableMap<String, MutableStateFlow<ByteArray>> = mutableMapOf<String, MutableStateFlow<ByteArray>>()
    public val notifyChannels: Map<String, StateFlow<ByteArray>> =
        _notifyChannels
            .map { it ->
                val key = it.key
                val value = it.value
                Pair(key, value.asStateFlow())
            }.toMap()

    private fun updateNotifyChannels() {
        notifyChannels.plus(
            _notifyChannels
                .map { it ->
                    val key = it.key
                    val value = it.value
                    Pair(key, value.asStateFlow())
                }.toMap()
        )
    }

    private fun uniqueCharaKey(serviceUuid: UUID, characteristicUuid: UUID): String {
        return "${serviceUuid.toString()}::${characteristicUuid.toString()}"
    }

    /**
     * Operation queue to serialize all GATT operations
     */
    private val operationQueue: ConcurrentLinkedQueue<GattOperation> = ConcurrentLinkedQueue<GattOperation>()

    @OptIn(ExperimentalAtomicApi::class)
    private val currentOperation: AtomicReference<GattOperation?> = AtomicReference(null)

    @OptIn(ExperimentalAtomicApi::class)
    private fun enqueue(operation: GattOperation) {
        operationQueue.add(operation)
        next()
    }

    @OptIn(ExperimentalAtomicApi::class)
    private fun next() {
        if (currentOperation.load() != null) return
        currentOperation.store(operationQueue.poll())
        operate()
    }

    @OptIn(ExperimentalAtomicApi::class)
    private fun operate() {
        val operation = currentOperation.load()
        operation ?: return
        when (operation.operationType) {
            GattOperationType.READ_CHARACTERISTIC -> {
                next()
            }
            GattOperationType.WRITE_CHARACTERISTIC -> {
                next()
            }
            GattOperationType.READ_DESCRIPTOR -> {
                next()
            }
            GattOperationType.WRITE_DESCRIPTOR -> {
                next()
            }
            GattOperationType.ENABLE_NOTIFICATION -> {
                next()
            }
            GattOperationType.DISABLE_NOTIFICATION -> {
                next()
            }
            GattOperationType.SERVICE_DISCOVERY -> {
                next()
            }
            GattOperationType.REQUEST_MTU -> {
                next()
            }
        }
    }

    /**
     * Connect to a GATT peripheral
     *
     * Targets: Versions >= Oreo (API 26)
     *
     * @param connectAutomatically Whether to directly connect to the remote device (false) or to automatically
     * connect as soon as the remote device becomes available (true).
     * Defaults to false
     * @param bluetoothTransportType preferred transport for GATT connections to remote dual-mode devices
     * TRANSPORT_AUTO or TRANSPORT_BREDR or TRANSPORT_LE
     * Defaults to TRANSPORT_LE
     * @param phy preferred PHY for connections to remote LE device. Bitwise OR of
     * PHY_LE_1M_MASK, PHY_LE_2M_MASK, and PHY_LE_CODED_MASK.
     * This option does not take effect if autoConnect is set to true.
     * Defaults to PHY_LE_1M_MASK for compatibility
     */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    @RequiresApi(Build.VERSION_CODES.O)
    public suspend fun connectDevice(
        connectAutomatically: Boolean = false,
        bluetoothTransportType: Int = BluetoothDevice.TRANSPORT_LE,
        phy: Int = BluetoothDevice.PHY_LE_1M,
    ) {
        checkBluetoothLeReady(context)
        if (_deviceStatus.value >= GattDeviceStatus.CONNECTING) {
            Timber.i("Already connected to device. Skipped connect call.")
            return
        }
        _deviceStatus.value = GattDeviceStatus.CONNECTING
        bluetoothDevice.connectGatt(
            context,
            connectAutomatically,
            gattCallback,
            bluetoothTransportType,
            phy,
            Handler(),
        )
    }

    /**
     * Connect to a GATT peripheral
     *
     * Targets: Versions < Oreo (API 26)
     *
     * @param connectAutomatically Whether to directly connect to the remote device (false) or to automatically
     * connect as soon as the remote device becomes available (true).
     * Defaults to false
     * @param bluetoothTransportType preferred transport for GATT connections to remote dual-mode devices
     * TRANSPORT_AUTO or TRANSPORT_BREDR or TRANSPORT_LE
     * Defaults to TRANSPORT_LE
     */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    public suspend fun connectDevice(
        connectAutomatically: Boolean,
        bluetoothTransportType: Int = BluetoothDevice.TRANSPORT_LE,
    ) {
        checkBluetoothLeReady(context)
        if (_deviceStatus.value >= GattDeviceStatus.CONNECTING) {
            Timber.i("Already connected to device. Skipped connect call.")
            return
        }
        _deviceStatus.value = GattDeviceStatus.CONNECTING
        bluetoothDevice.connectGatt(
            context,
            connectAutomatically,
            gattCallback,
            bluetoothTransportType,
        )
    }

    public suspend fun disconnectDevice() {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value <= GattDeviceStatus.DISCONNECTING -> {
                Timber.i("Device not connected. Skipped disconnect call.")
                return
            }
            _deviceStatus.value == GattDeviceStatus.CONNECTING -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun forceDisconnectDevice() {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value <= GattDeviceStatus.DISCONNECTING -> {
                Timber.i("Device not connected. Skipped disconnect call.")
                return
            }
            _deviceStatus.value == GattDeviceStatus.CONNECTING -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun discoverServices() {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun negotiateMtu(mtu: Int) {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun writeCharacteristic(serviceUuid: UUID, characteristicUuid: UUID, data: ByteArray) {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun readCharacteristic(serviceUuid: UUID, characteristicUuid: UUID): ByteArray? {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return null
            }
        }
        return byteArrayOf()
    }

    public suspend fun writeDescriptor(
        serviceUuid: UUID,
        characteristicUuid: UUID,
        descriptorUUID: UUID,
        data: ByteArray
    ) {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
    }

    public suspend fun readDescriptor(serviceUuid: UUID, characteristicUuid: UUID, descriptorUUID: UUID): ByteArray? {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return null
            }
        }
        return byteArrayOf()
    }

    public suspend fun readRssi(): Int? {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return null
            }
        }
        return 0
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    public suspend fun enableNotify(serviceUuid: UUID, characteristicUuid: UUID) {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
        val characteristic = getCharacteristic(serviceUuid, characteristicUuid)
        val properties = characteristic?.properties
        if ((properties?.and(BluetoothGattCharacteristic.PROPERTY_NOTIFY)) == 0) {
            val error = CharacteristicPropertyNotSupported(serviceUuid.toString(), characteristicUuid.toString(),
                GattCharacteristicProperty.NOTIFY)
            Timber.e(error)
            throw error
        }
        if (gattDevice?.setCharacteristicNotification(characteristic, true) != true) {
            throw CentralNotifyEnableFailed(serviceUuid.toString(),characteristicUuid.toString())
        }
        writeDescriptor(serviceUuid, characteristicUuid,
            CCCD_DESCRIPTOR_UUID, ENABLE_NOTIFY_VALUE)
        _notifyChannels[uniqueCharaKey(serviceUuid, characteristicUuid)] = MutableStateFlow(byteArrayOf())
        updateNotifyChannels()
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    public suspend fun disableNotify(serviceUuid: UUID, characteristicUuid: UUID) {
        checkBluetoothLeReady(context)
        when {
            _deviceStatus.value < GattDeviceStatus.CONNECTED -> {
                throw DeviceNotConnected()
            }
            _deviceStatus.value > GattDeviceStatus.CONNECTED -> {
                Timber.i("Device busy.")
                return
            }
        }
        val characteristic = getCharacteristic(serviceUuid, characteristicUuid)
        val properties = characteristic?.properties
        if ((properties?.and(BluetoothGattCharacteristic.PROPERTY_NOTIFY)) == 0) {
            val error = CharacteristicPropertyNotSupported(serviceUuid.toString(), characteristicUuid.toString(),
                GattCharacteristicProperty.NOTIFY)
            Timber.e(error)
            throw error
        }
        if (gattDevice?.setCharacteristicNotification(characteristic, false) != true) {
            throw CentralNotifyEnableFailed(serviceUuid.toString(),characteristicUuid.toString())
        }
        writeDescriptor(serviceUuid, characteristicUuid,
            CCCD_DESCRIPTOR_UUID, DISABLE_NOTIFY_VALUE)
        _notifyChannels.remove(uniqueCharaKey(serviceUuid, characteristicUuid))
        updateNotifyChannels()
    }

    private fun getService(serviceUuid: UUID): BluetoothGattService? {
        return gattDevice?.getService(serviceUuid)
    }
    private fun getCharacteristic(serviceUuid: UUID, characteristicUuid: UUID): BluetoothGattCharacteristic? {
        return getService(serviceUuid)?.getCharacteristic(characteristicUuid)
    }
    private fun getDescriptor(serviceUuid: UUID, characteristicUuid: UUID, descriptorUuid: UUID): BluetoothGattDescriptor? {
        return getCharacteristic(serviceUuid, characteristicUuid)?.getDescriptor(descriptorUuid)
    }
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun reset() {
        gattDevice?.close()
        gattDevice = null
        _deviceStatus.value = GattDeviceStatus.DISCONNECTED
        _notifyChannels.clear()
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            super.onConnectionStateChange(gatt, status, newState)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            super.onServicesDiscovered(gatt, status)
        }

        override fun onServiceChanged(gatt: BluetoothGatt) {
            super.onServiceChanged(gatt)
        }

        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            super.onMtuChanged(gatt, mtu, status)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?,
            status: Int,
        ) {
            super.onCharacteristicWrite(gatt, characteristic, status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            super.onCharacteristicRead(gatt, characteristic, value, status)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?,
            status: Int,
        ) {
            super.onCharacteristicRead(gatt, characteristic, status)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            super.onDescriptorWrite(gatt, descriptor, status)
        }

        override fun onDescriptorRead(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
            value: ByteArray,
        ) {
            super.onDescriptorRead(gatt, descriptor, status, value)
        }

        @Deprecated("Deprecated in Java")
        override fun onDescriptorRead(gatt: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            super.onDescriptorRead(gatt, descriptor, status)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            super.onCharacteristicChanged(gatt, characteristic, value)
            val notifyChannel = _notifyChannels.get(uniqueCharaKey(
                characteristic.service.uuid,
                characteristic.uuid)
            ) ?: return
            notifyChannel.value = value
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt?, characteristic: BluetoothGattCharacteristic?) {
            super.onCharacteristicChanged(gatt, characteristic)
            characteristic ?: return
            val notifyChannel = _notifyChannels.get(uniqueCharaKey(
                characteristic.service.uuid,
                characteristic.uuid)
            ) ?: return
            notifyChannel.value = characteristic.value
        }
    }
}
