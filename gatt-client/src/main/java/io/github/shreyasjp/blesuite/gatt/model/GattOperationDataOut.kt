package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model

import java.util.UUID

interface GattOperationDataOut

data class ReadCharacteristicDataOut(
    val data: ByteArray
): GattOperationDataOut

data class ReadDescriptorDataOut(
    val data: ByteArray
): GattOperationDataOut

data class ReadRssiDataOut(
    val rssi: Int
): GattOperationDataOut

object NoDataOut: GattOperationDataOut
