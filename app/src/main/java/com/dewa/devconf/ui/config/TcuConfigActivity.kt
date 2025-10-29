package com.dewa.devconf.config

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import androidx.appcompat.app.AppCompatActivity
import com.dewa.devconf.databinding.ActivityTcuConfigBinding
import com.dewa.devconf.connection.BluetoothConnectionHolder
import java.io.IOException
import java.util.UUID

class TcuConfigActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTcuConfigBinding
    private var socket: BluetoothSocket? = null
    private var deviceAddress: String? = null
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTcuConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        deviceAddress = intent.getStringExtra("device_address")

        binding.btnSendConfig.setOnClickListener { sendConfigPacket() }
        binding.btnDisconnect.setOnClickListener { disconnect() }
        binding.btnRestartDevice.setOnClickListener { restartDevice() }
        binding.btnFetchLogs.setOnClickListener { fetchLogs() }
    }

    private fun sendConfigPacket() {
        val ssid = binding.etWifiSsid.text?.toString()?.trim().orEmpty()
        val pass = binding.etWifiPassword.text?.toString()?.trim().orEmpty()
        val tcuId = binding.etTcuId.text?.toString()?.trim().orEmpty()
        val devId = binding.etDeviceId.text?.toString()?.trim().orEmpty()

        // Build single string packet. Example format: KEY=VALUE pairs separated by ';' and terminated by '\n'
        val parts = mutableListOf<String>()
        if (ssid.isNotEmpty()) parts.add("SSID=${ssid}")
        if (pass.isNotEmpty()) parts.add("PWD=${pass}")
        if (tcuId.isNotEmpty()) parts.add("TCU=${tcuId}")
        if (devId.isNotEmpty()) parts.add("DEV=${devId}")
        val packet = (if (parts.isEmpty()) "PING=1" else parts.joinToString(";")) + "\n"
        Log.d("TcuConfig", "Packet to send: $packet")

        Thread {
            try {
                val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                val adapter: BluetoothAdapter = manager.adapter ?: throw IOException("Bluetooth adapter null")

                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    runOnUiThread { Toast.makeText(this, "Bluetooth permission missing", Toast.LENGTH_SHORT).show() }
                    return@Thread
                }

                val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
                if (BluetoothConnectionHolder.isConnected() && BluetoothConnectionHolder.getDeviceAddress() == device.address) {
                    socket = BluetoothConnectionHolder.getSocket()
                } else {
                    try { adapter.cancelDiscovery() } catch (_: SecurityException) {}
                    Log.d("TcuConfig", "Connecting to ${device.address} …")
                    socket = BluetoothConnectionHolder.connect(device)
                    Log.d("TcuConfig", "Connected, sending packet …")
                }

                val out = socket!!.outputStream
                val `in` = socket!!.inputStream
                try {
                    out.write(packet.toByteArray())
                    out.flush()
                } catch (writeErr: Exception) {
                    // Try one reconnect and resend in case server closed RFCOMM
                    try { BluetoothConnectionHolder.disconnect() } catch (_: Exception) {}
                    val reconnected = try {
                        socket = BluetoothConnectionHolder.connect(device)
                        true
                    } catch (_: Exception) { false }
                    if (reconnected) {
                        out.write(packet.toByteArray())
                        out.flush()
                    } else {
                        throw writeErr
                    }
                }

                // Faster response window for quick transfer
                val start = System.currentTimeMillis()
                val ackBuffer = StringBuilder()
                val tmp = ByteArray(256)
                while (System.currentTimeMillis() - start < 1000) {
                    if (`in`.available() > 0) {
                        val read = `in`.read(tmp)
                        if (read > 0) {
                            val chunk = String(tmp, 0, read)
                            ackBuffer.append(chunk)
                            if (ackBuffer.contains("ACK") || ackBuffer.contains("OK")) break
                        }
                    } else {
                        Thread.sleep(20)
                    }
                }

                val ack = ackBuffer.toString()
                Log.d("TcuConfig", "Response: $ack")
                runOnUiThread {
                    if (ack.contains("ACK")) {
                        Toast.makeText(this, "Configuration sent successfully ✅", Toast.LENGTH_SHORT).show()
                        binding.txtConnectionStatus.text = "Status: Config ACK received ✅"
                    } else {
                        Toast.makeText(this, "No ACK received (timeout)", Toast.LENGTH_SHORT).show()
                        binding.txtConnectionStatus.text = "Status: No ACK (timeout)"
                    }
                }
            } catch (e: Exception) {
                Log.e("TcuConfig", "Send failed", e)
                runOnUiThread {
                    Toast.makeText(this, "Send failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    binding.txtConnectionStatus.text = "Status: Send failed ❌"
                }
            }
        }.start()
    }

    private fun disconnect() {
        BluetoothConnectionHolder.disconnect()
        socket = null
        Toast.makeText(this, "Disconnected", Toast.LENGTH_SHORT).show()
        binding.txtConnectionStatus.text = "Status: Disconnected"
    }

    private fun restartDevice() {
        Thread {
            try {
                val s = socket ?: return@Thread
                s.outputStream.write("RESTART\n".toByteArray())
                s.outputStream.flush()
                runOnUiThread { Toast.makeText(this, "Restart command sent", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Restart failed: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }

    private fun fetchLogs() {
        Thread {
            try {
                val s = socket ?: return@Thread
                s.outputStream.write("LOGS\n".toByteArray())
                s.outputStream.flush()
                runOnUiThread { Toast.makeText(this, "Logs requested", Toast.LENGTH_SHORT).show() }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Fetch logs failed: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }
}