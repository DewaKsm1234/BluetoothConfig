package com.dewa.devconf.ui.device

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.dewa.devconf.databinding.ActivityLaptopConfigBinding
import java.io.IOException
import java.util.*

class LaptopConfigActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLaptopConfigBinding

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        manager.adapter
    }

    private var acceptThread: AcceptThread? = null

    companion object {
        private const val TAG = "LaptopConfig"
        private const val NAME = "LaptopConnection"
        private val MY_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    // Runtime permission launcher
    private val requestBluetoothPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startAcceptThread()
            else Toast.makeText(this, "Bluetooth permission denied", Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLaptopConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val deviceAddress = intent.getStringExtra("device_address")
        binding.tvDeviceInfo.text = "Connected to: $deviceAddress"

        checkBluetoothPermissionAndStart()
    }

    private fun checkBluetoothPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestBluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                startAcceptThread()
            }
        } else {
            startAcceptThread()
        }
    }

    private fun startAcceptThread() {
        acceptThread = AcceptThread()
        acceptThread?.start()
    }

    private fun manageMyConnectedSocket(socket: BluetoothSocket) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "No permission to manage Bluetooth connection", Toast.LENGTH_SHORT)
                .show()
            return
        }

        Log.d(TAG, "Device connected: ${socket.remoteDevice.name}")
        try {
            val inputStream = socket.inputStream
            val outputStream = socket.outputStream
            outputStream.write("Hello from Android!".toByteArray())
            // 🔹 You can add more communication logic here
        } catch (e: IOException) {
            Log.e(TAG, "Error managing connected socket", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        acceptThread?.cancel()
    }

    private inner class AcceptThread : Thread() {

        private val mmServerSocket: BluetoothServerSocket? by lazy(LazyThreadSafetyMode.NONE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(
                    this@LaptopConfigActivity,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                // Permission not granted
                Log.e(TAG, "BLUETOOTH_CONNECT permission not granted")
                null
            } else {
                try {
                    bluetoothAdapter?.listenUsingInsecureRfcommWithServiceRecord(NAME, MY_UUID)
                } catch (e: SecurityException) {
                    Log.e(TAG, "Bluetooth permission missing or SecurityException", e)
                    null
                } catch (e: IOException) {
                    Log.e(TAG, "Failed to create server socket", e)
                    null
                }
            }
        }


        override fun run() {
            var shouldLoop = true
            while (shouldLoop) {
                val socket: BluetoothSocket? = try {
                    mmServerSocket?.accept()
                } catch (e: IOException) {
                    Log.e(TAG, "Socket's accept() method failed", e)
                    shouldLoop = false
                    null
                }
                socket?.also {
                    manageMyConnectedSocket(it)
                    try {
                        mmServerSocket?.close()
                    } catch (e: IOException) {
                        Log.e(TAG, "Could not close server socket", e)
                    }
                    shouldLoop = false
                }
            }
        }

        fun cancel() {
            try {
                mmServerSocket?.close()
            } catch (e: IOException) {
                Log.e(TAG, "Could not close the server socket", e)
            }
        }
    }
}
