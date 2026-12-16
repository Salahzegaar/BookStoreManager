package com.example.bookstoremanager

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import java.io.OutputStream
import java.util.UUID

/**
 * Small Bluetooth SPP printer boundary. UI can discover paired devices and
 * print without knowing socket details. Existing connectToPrinter/printText
 * behavior is preserved for compatibility.
 */
class BluetoothPrinterManager(private val context: Context? = null) {
    @Suppress("DEPRECATION")
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var bluetoothSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null

    private val uuidSpp: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDevice> {
        return try {
            if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return emptyList()
            bluetoothAdapter.bondedDevices.toList().sortedBy { it.name.orEmpty().lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToPrinter(printerName: String): Boolean {
        return try {
            val adapter = bluetoothAdapter ?: return false
            if (!adapter.isEnabled) return false
            val printerDevice = adapter.bondedDevices.firstOrNull { it.name == printerName } ?: return false
            bluetoothSocket?.close()
            bluetoothSocket = printerDevice.createRfcommSocketToServiceRecord(uuidSpp)
            bluetoothSocket?.connect()
            outputStream = bluetoothSocket?.outputStream
            outputStream != null
        } catch (_: Exception) {
            disconnect()
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun printReceipt(
        deviceAddress: String,
        text: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        Thread {
            val success = try {
                val adapter = bluetoothAdapter
                if (adapter == null || !adapter.isEnabled) {
                    throw IllegalStateException("البلوتوث مغلق أو غير مدعوم.")
                }
                val device = adapter.getRemoteDevice(deviceAddress)
                bluetoothSocket?.close()
                bluetoothSocket = device.createRfcommSocketToServiceRecord(uuidSpp)
                bluetoothSocket?.connect()
                outputStream = bluetoothSocket?.outputStream
                if (outputStream == null) throw IllegalStateException("تعذر فتح قناة الطباعة.")
                printText(text)
                true
            } catch (e: Exception) {
                false
            }
            val message = if (success) "تم إرسال الفاتورة للطابعة بنجاح." else "تعذر الاتصال بالطابعة. تحقق من الاقتران والبلوتوث."
            android.os.Handler(android.os.Looper.getMainLooper()).post { onComplete(success, message) }
            disconnect()
        }.start()
    }

    fun printText(text: String) {
        try {
            val os = outputStream ?: return
            os.write(byteArrayOf(0x1B, 0x40))
            os.write(byteArrayOf(0x1B, 0x61, 0x01))
            os.write(text.toByteArray(Charsets.UTF_8))
            os.write("\n\n\n\n".toByteArray())
            os.flush()
        } catch (_: Exception) {
        }
    }

    fun disconnect() {
        try { outputStream?.close() } catch (_: Exception) {}
        try { bluetoothSocket?.close() } catch (_: Exception) {}
        outputStream = null
        bluetoothSocket = null
    }
}
