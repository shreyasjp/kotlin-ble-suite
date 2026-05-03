package io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model

import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattOperationStatus
import io.github.shreyasjp.blesuite.io.github.shreyasjp.blesuite.gatt.model.enums.GattOperationType

data class GattOperation(
    val operationType: GattOperationType,
    val dataIn: GattOperationDataIn,
    val dataOut: GattOperationDataOut,
    val operationCompletedCallback: () -> Unit,
    val operationStatus: GattOperationStatus
)
