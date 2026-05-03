package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.BluetoothHardwareNotAvailable
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.BluetoothLeNotSupported
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.BluetoothNotEnabled
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.errors.BluetoothPermissionNotGranted

private fun checkPermission(context: Context, permission: String): Boolean {
    return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}

private fun isBluetoothLeSupported(context: Context): Boolean {
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
}

private fun isBluetoothPermissionGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        checkPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
    } else checkPermission(context, Manifest.permission.BLUETOOTH)
}

private fun getBluetoothAdapter(context: Context): BluetoothAdapter {
    if (!isBluetoothPermissionGranted(context)) throw BluetoothPermissionNotGranted()
    val bluetoothManager: BluetoothManager = context.getSystemService(BluetoothManager::class.java)
    val bluetoothAdapter: BluetoothAdapter = bluetoothManager.getAdapter() ?: throw BluetoothHardwareNotAvailable()
    return bluetoothAdapter
}

private fun isBluetoothEnabled(context: Context): Boolean {
    return getBluetoothAdapter(context).isEnabled()
}

public fun checkBluetoothLeReady(context: Context): Boolean {
    if (!isBluetoothLeSupported(context)) throw BluetoothLeNotSupported()
    if (!isBluetoothEnabled(context)) throw BluetoothNotEnabled()
    return true
}
