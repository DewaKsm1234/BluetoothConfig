package com.dewa.devconf.scan

import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.*
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.dewa.devconf.databinding.ActivityDeviceScanBinding
import com.dewa.devconf.config.TcuConfigActivity
import com.dewa.devconf.utils.PermissionUtils
import com.dewa.devconf.connection.BluetoothConnectionHolder
import java.util.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import com.dewa.devconf.device.DeviceListAdapter
import com.dewa.devconf.connection.PairedDevicesActivity


class DeviceScanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeviceScanBinding
    private lateinit var deviceListAdapter: DeviceListAdapter

    // Lists for Classic and BLE devices
    private val classicDevices = mutableListOf<BluetoothDevice>()
    private val bleDevices = mutableListOf<BluetoothDevice>()

    // Bluetooth objects without delegated property
    private var bluetoothManager: BluetoothManager? = null
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothLeScanner: BluetoothLeScanner? = null

    private var isBleScanning = false
    private var isClassicScanning = false
    private val handler = Handler(Looper.getMainLooper())
    private val SCAN_PERIOD = 2_000L
    private val TCU_SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    companion object {
        private const val TAG = "DeviceScanActivity"
    }

    // Classic scan receiver
    private val classicReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    device?.let {
                        if (classicDevices.none { it.address == device.address }) {
                            classicDevices.add(device)
                            deviceListAdapter.notifyItemInserted(classicDevices.size - 1)
                            Log.d(TAG, "Classic device found: ${safeGetDeviceName(device)} (${device.address})")
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    isClassicScanning = false
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeviceScanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ✅ Handle back press (gesture + button)
        onBackPressedDispatcher.addCallback(this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handler.removeCallbacksAndMessages(null)
                    stopClassicScan()
                    stopBleScan()
                    Log.d(TAG, "Back pressed → scans stopped ✅")
                    finish()
                }
            }
        )


        bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager?.adapter

        // Recycler setup
        deviceListAdapter = DeviceListAdapter(
            this,
            classicDevices,
            onConnectClick = { connectToDevice(it) },
            onSecondaryClick = { },
            secondaryText = ""
        )
        binding.recyclerDevices.layoutManager = LinearLayoutManager(this)
        binding.recyclerDevices.adapter = deviceListAdapter

        // Classic scan button
        binding.btnScanClassic.setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            stopBleScan()
            startClassicScan()
        }

        // BLE scan button
        binding.btnScan.setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            stopClassicScan()
            startBleScan()
        }

        // Paired devices
        binding.ShowPairedDevices.setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            stopClassicScan()
            stopBleScan()
            startActivity(Intent(this, PairedDevicesActivity::class.java))
        }
    }



    override fun onPause() {
        super.onPause()
        stopClassicScan()
        stopBleScan()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopClassicScan()
        stopBleScan()
        try { unregisterReceiver(classicReceiver) } catch (_: Exception) {}
    }

    // -------------------
    // CLASSIC SCAN
    // -------------------
    private val enableBluetoothLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                // Bluetooth has been enabled
                Toast.makeText(this, "Bluetooth enabled", Toast.LENGTH_SHORT).show()
                // Optionally, restart your scan
                startClassicScan()
            } else {
                Toast.makeText(this, "Bluetooth not enabled", Toast.LENGTH_SHORT).show()
            }
        }

    private fun startClassicScan() {
        if (!PermissionUtils.hasBluetoothPermissions(this)) {
            Toast.makeText(this, "Bluetooth permission required", Toast.LENGTH_SHORT).show()
            return
        }

        if (bluetoothAdapter?.isEnabled != true) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(enableBtIntent)
            return
        }

    classicDevices.clear()
        deviceListAdapter.notifyDataSetChanged()

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        registerReceiver(classicReceiver, filter)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
            // If a discovery is already running, cancel it for immediate restart
            try {
                if (bluetoothAdapter?.isDiscovering == true) {
                    bluetoothAdapter?.cancelDiscovery()
                }
            } catch (_: SecurityException) {}

            bluetoothAdapter?.startDiscovery()
            isClassicScanning = true
        } else {
            Toast.makeText(this, "Missing BLUETOOTH_CONNECT permission", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopClassicScan() {
        if (isClassicScanning) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                bluetoothAdapter?.cancelDiscovery()
            }
            isClassicScanning = false
        }
    }

    // -------------------
    // BLE SCAN
    // -------------------
    private fun startBleScan() {
        if (!PermissionUtils.hasBluetoothPermissions(this)) {
            Toast.makeText(this, "Bluetooth permission required", Toast.LENGTH_SHORT).show()
            return
        }
        if (bluetoothAdapter?.isEnabled != true) {
            Toast.makeText(this, "Enable Bluetooth first", Toast.LENGTH_SHORT).show()
            return
        }

        bleDevices.clear()
        deviceListAdapter = DeviceListAdapter(this, bleDevices,
            onConnectClick = { connectToDevice(it) },
            onSecondaryClick = { },
            secondaryText = "")
        binding.recyclerDevices.adapter = deviceListAdapter

        bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
        if (bluetoothLeScanner == null) {
            Toast.makeText(this, "BLE not supported", Toast.LENGTH_SHORT).show()
            return
        }

        val filters = emptyList<ScanFilter>() // placeholder; could be filtered by category
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        // If a BLE scan is already running, stop it for immediate restart
        if (isBleScanning) {
            stopBleScan()
        }
        isBleScanning = true
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
            bluetoothLeScanner?.startScan(filters, settings, bleScanCallback)
        }
    }

    private fun stopBleScan() {
        if (isBleScanning) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                bluetoothLeScanner?.stopScan(bleScanCallback)
            }
            isBleScanning = false
        }
    }

    private val bleScanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            if (bleDevices.none { it.address == device.address }) {
                bleDevices.add(device)
                deviceListAdapter.notifyItemInserted(bleDevices.size - 1)
                Log.d(TAG, "BLE device found: ${safeGetDeviceName(device)} (${device.address})")
            }
        }
        override fun onBatchScanResults(results: List<ScanResult>) {
            results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
        }
        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE Scan failed with error: $errorCode")
            Toast.makeText(this@DeviceScanActivity, "BLE Scan failed: $errorCode", Toast.LENGTH_SHORT).show()
        }
    }

    // -------------------
    // CONNECT & PAIR
    // -------------------
    private fun connectToDevice(device: BluetoothDevice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1001)
            return
        }
        Thread {
            try {
                if (BluetoothConnectionHolder.isConnected() && BluetoothConnectionHolder.getDeviceAddress() == device.address) {
                    runOnUiThread {
                        Toast.makeText(this, "Already connected to ${safeGetDeviceName(device)}", Toast.LENGTH_SHORT).show()
                        val intent = Intent(this, TcuConfigActivity::class.java)
                        intent.putExtra("device_address", device.address)
                        startActivity(intent)
                    }
                    return@Thread
                }

                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    bluetoothAdapter?.cancelDiscovery()
                }

                // Merge pair + connect: if not bonded, pair first
                val isBonded = try { device.bondState == BluetoothDevice.BOND_BONDED } catch (_: SecurityException) { false }
                if (!isBonded) {
                    try {
                        val started = device.createBond()
                        if (started) {
                            val startWait = System.currentTimeMillis()
                            while (System.currentTimeMillis() - startWait < 8000) {
                                val state = try { device.bondState } catch (_: SecurityException) { BluetoothDevice.BOND_NONE }
                                if (state == BluetoothDevice.BOND_BONDED) break
                                if (state == BluetoothDevice.BOND_NONE) break
                                Thread.sleep(150)
                            }
                        }
                    } catch (_: Exception) {}
                }

                val socket = BluetoothConnectionHolder.connect(device)
                runOnUiThread {
                    Toast.makeText(this, "Connected to ${safeGetDeviceName(device)}", Toast.LENGTH_SHORT).show()
                    val intent = Intent(this, TcuConfigActivity::class.java)
                    intent.putExtra("device_address", device.address)
                    startActivity(intent)
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "Connection failed: ${e.message}", Toast.LENGTH_SHORT).show() }
                Log.e(TAG, "Connection failed", e)
            }
        }.start()
    }

//    private fun pairWithDevice(device: BluetoothDevice) {
//        if (!PermissionUtils.hasBluetoothPermissions(this)) {
//            Toast.makeText(this, "Bluetooth permission required", Toast.LENGTH_SHORT).show()
//            return
//        }
//        try {
//            val success = device.createBond()
//            if (success) Toast.makeText(this, "Pairing started: ${safeGetDeviceName(device)}", Toast.LENGTH_SHORT).show()
//        } catch (e: SecurityException) {
//            Toast.makeText(this, "Missing permission to pair", Toast.LENGTH_SHORT).show()
//        }
//    }

    private fun safeGetDeviceName(device: BluetoothDevice): String {
        return if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
            device.name ?: "Unknown"
        } else {
            "Unknown (No Permission)"
        }
    }
}


