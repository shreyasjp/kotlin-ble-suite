package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model

import java.util.UUID

interface GattOperationDataIn

data class WriteCharacteristicDataIn(
    val serviceUUID: UUID,
    val characteristicUUID: UUID,
    val data: ByteArray
): GattOperationDataIn

data class WriteDescriptorDataIn(
    val serviceUUID: UUID,
    val characteristicUUID: UUID,
    val descriptorUUID: UUID,
    val data: ByteArray
): GattOperationDataIn

data class ReadCharacteristicDataIn(
    val serviceUUID: UUID,
    val characteristicUUID: UUID,
): GattOperationDataIn

data class ReadDescriptorDataIn(
    val serviceUUID: UUID,
    val characteristicUUID: UUID,
    val descriptorUUID: UUID,
): GattOperationDataIn

data class NegotiateMtuDataIn(
    val mtu: Int
): GattOperationDataIn

object NoDataIn: GattOperationDataIn
