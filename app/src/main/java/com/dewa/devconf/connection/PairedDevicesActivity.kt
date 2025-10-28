package com.dewa.devconf.connection

import android.Manifest
import android.bluetooth.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.dewa.devconf.databinding.ActivityPairedDevicesBinding
import com.dewa.devconf.config.TcuConfigActivity
import android.content.Intent

class PairedDevicesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPairedDevicesBinding
    private val pairedDevicesList = mutableListOf<BluetoothDevice>()
    private lateinit var adapter: com.dewa.devconf.device.DeviceListAdapter

    private val bluetoothManager by lazy {
        getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    }

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        bluetoothManager.adapter
    }

    companion object {
        private const val TAG = "PairedDevicesActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPairedDevicesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.listViewPaired.layoutManager = LinearLayoutManager(this)
        adapter = com.dewa.devconf.device.DeviceListAdapter(
            this,
            pairedDevicesList,
            onConnectClick = { device -> connectToDeviceAsync(device) },
            onSecondaryClick = { device -> forgetDevice(device) },
            secondaryText = "Forget"
        )
        binding.listViewPaired.adapter = adapter

        loadPairedDevices()
    }

    private fun loadPairedDevices() {
        if (!hasBtPermission()) {
            Toast.makeText(this, "Bluetooth permission required", Toast.LENGTH_SHORT).show()
            return
        }
        val bonded = try { bluetoothAdapter?.bondedDevices } catch (_: SecurityException) { null }
        pairedDevicesList.clear()
        if (!bonded.isNullOrEmpty()) pairedDevicesList.addAll(bonded)
        adapter.notifyDataSetChanged()
    }

    private fun connectToDeviceAsync(device: BluetoothDevice) {
        Thread {
            try {
                if (!hasBtConnectPermission()) {
                    runOnUiThread { Toast.makeText(this, "Bluetooth permission missing", Toast.LENGTH_SHORT).show() }
                    return@Thread
                }
                bluetoothAdapter?.cancelDiscovery()
                val socket = BluetoothConnectionHolder.connect(device)
                runOnUiThread {
                    Toast.makeText(this, "Connected to ${device.name ?: device.address}", Toast.LENGTH_SHORT).show()
                    val intent = Intent(this, TcuConfigActivity::class.java)
                    intent.putExtra("device_address", device.address)
                    startActivity(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Connection failed", e)
                runOnUiThread { Toast.makeText(this, "Connection failed: ${e.message}", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }

    private fun forgetDevice(device: BluetoothDevice) {
        try {
            val method = device.javaClass.getMethod("removeBond")
            val result = method.invoke(device) as Boolean
            if (result) {
                Toast.makeText(this, "Device forgotten", Toast.LENGTH_SHORT).show()
                loadPairedDevices()
            } else {
                Toast.makeText(this, "Failed to forget device", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error forgetting device", e)
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDeviceOptions(device: BluetoothDevice) {
        val options = mutableListOf<String>()
        if (BluetoothConnectionHolder.isConnected() && BluetoothConnectionHolder.getDeviceAddress() == device.address) options.add("Disconnect")
        options.add("Forget Device")
        AlertDialog.Builder(this)
            .setTitle(device.name ?: device.address)
            .setItems(options.toTypedArray()) { _, which ->
                when (options[which]) {
                    "Disconnect" -> BluetoothConnectionHolder.disconnect()
                    "Forget Device" -> forgetDevice(device)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun hasBtPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun hasBtConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
    }
}


