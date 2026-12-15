package org.tdgs.ph.workout

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import java.util.UUID
import org.tdgs.ph.R
import org.tdgs.ph.Str

internal fun bluetoothUuid(shortId: String) = UUID.fromString("0000$shortId-0000-1000-8000-00805f9b34fb")
private val batteryService = bluetoothUuid("180f")
private val batteryLevel = bluetoothUuid("2a19")
internal val heartService = bluetoothUuid("180d")
internal val heartScanFilter = ScanFilter.Builder().setServiceUuid(ParcelUuid(heartService)).build()
internal val heartScanSettings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

@SuppressLint("MissingPermission")
internal class ChestStrap(
    context: Context,
    private val address: String,
    private val status: (String) -> Unit,
    private val pulse: (HeartMeasurement) -> Unit,
    private val battery: (Int) -> Unit,
) : AutoCloseable {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
    private var gatt: BluetoothGatt? = null
    private var closed = false
    private val deadline = Runnable { retry(Str.get(R.string.strap_unavailable)) }

    @Suppress("DEPRECATION") // The transport overload supports Android 10 and later.
    fun connect() {
        if (closed) return
        status(Str.get(R.string.strap_connecting))
        gatt = runCatching {
            adapter?.getRemoteDevice(address)?.connectGatt(app, false, callback, BluetoothDevice.TRANSPORT_LE)
        }.getOrNull()
        handler.postDelayed(deadline, if (gatt == null) 4000 else 15000)
    }

    private fun retry(message: String) {
        handler.removeCallbacks(deadline)
        releaseGatt()
        if (closed) return
        status(message)
        handler.postDelayed({ connect() }, 4000)
    }

    private fun releaseGatt() {
        val current = gatt
        gatt = null
        runCatching { current?.close() }
    }

    private fun current(device: BluetoothGatt, action: () -> Unit) {
        handler.post {
            if (gatt === device && !closed) {
                try {
                    action()
                } catch (_: SecurityException) {
                    retry(Str.get(R.string.strap_no_permission))
                }
            }
        }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(device: BluetoothGatt, result: Int, state: Int) = current(device) {
            if (result != BluetoothGatt.GATT_SUCCESS || state == BluetoothProfile.STATE_DISCONNECTED) {
                retry(Str.get(R.string.strap_disconnected))
            } else if (state == BluetoothProfile.STATE_CONNECTED && !device.discoverServices()) {
                retry(Str.get(R.string.strap_no_services))
            }
        }

        @Suppress("DEPRECATION")
        override fun onServicesDiscovered(device: BluetoothGatt, result: Int) = current(device) {
            val measurement = device.getService(heartService)?.getCharacteristic(bluetoothUuid("2a37"))
            val descriptor = measurement?.getDescriptor(bluetoothUuid("2902"))
            if (result != BluetoothGatt.GATT_SUCCESS || measurement == null || descriptor == null ||
                !device.setCharacteristicNotification(measurement, true)
            ) {
                retry(Str.get(R.string.strap_no_hr_service))
                return@current
            }
            val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            val started = if (Build.VERSION.SDK_INT >= 33) {
                device.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
            } else {
                descriptor.setValue(value)
                device.writeDescriptor(descriptor)
            }
            if (!started) retry(Str.get(R.string.strap_no_subscribe))
        }

        override fun onDescriptorWrite(device: BluetoothGatt, descriptor: BluetoothGattDescriptor, result: Int) = current(device) {
            if (result == BluetoothGatt.GATT_SUCCESS) {
                handler.removeCallbacks(deadline)
                status(Str.get(R.string.strap_connected))
                device.getService(batteryService)?.getCharacteristic(batteryLevel)?.let {
                    if (it.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
                        device.readCharacteristic(it)
                    }
                }
            } else {
                retry(Str.get(R.string.strap_no_subscribe))
            }
        }

        override fun onCharacteristicRead(
            device: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            result: Int,
        ) = current(device) {
            if (characteristic.uuid == batteryLevel && result == BluetoothGatt.GATT_SUCCESS) {
                value.firstOrNull()?.toInt()?.takeIf { it in 0..100 }?.let(battery)
            }
        }

        @Deprecated("Compatibility callback for Android 12 and earlier")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(device: BluetoothGatt, characteristic: BluetoothGattCharacteristic, result: Int) {
            characteristic.value?.let { onCharacteristicRead(device, characteristic, it, result) }
        }

        override fun onCharacteristicChanged(device: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {
            if (characteristic.uuid != bluetoothUuid("2a37")) return
            decodeHeartMeasurement(value)?.let { measurement -> current(device) { pulse(measurement) } }
        }

        @Deprecated("Compatibility callback for Android 12 and earlier")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(device: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            characteristic.getValue()?.let { onCharacteristicChanged(device, characteristic, it) }
        }
    }

    override fun close() {
        closed = true
        handler.removeCallbacksAndMessages(null)
        releaseGatt()
    }
}
