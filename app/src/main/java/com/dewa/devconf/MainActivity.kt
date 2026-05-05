package com.dewa.devconf

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.dewa.devconf.databinding.ActivityMainBinding
import com.dewa.devconf.device.DeviceCategory
import com.dewa.devconf.device.CategoryAdapter
import com.dewa.devconf.scan.DeviceScanActivity
import com.dewa.devconf.utils.PermissionUtils
import android.Manifest
import android.bluetooth.BluetoothManager
//import android.content.Context
import android.content.pm.PackageManager

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }


    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.values.all { it }
            PermissionUtils.onPermissionResult(allGranted, this)
            if (allGranted) {
                enableBluetooth()
                val intent = Intent(this, DeviceScanActivity::class.java)
                startActivity(intent)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val categories = listOf(DeviceCategory.TCU, DeviceCategory.LAPTOP, DeviceCategory.MOBILE)
        val gridSpan = 2
        binding.recyclerCategories.layoutManager = GridLayoutManager(this, gridSpan)
        binding.recyclerCategories.adapter = CategoryAdapter(categories) { category ->
            if (!PermissionUtils.hasBluetoothPermissions(this)) {
                PermissionUtils.requestBluetoothPermissions(permissionLauncher)
            } else {
                enableBluetooth()
                val intent = Intent(this, DeviceScanActivity::class.java)
                intent.putExtra("category", category.name)
                startActivity(intent)
            }
        }
    }

    private fun updateBluetoothStatus() { /* No-op in grid UI; kept for future status UI */ }

    private fun enableBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                PermissionUtils.requestBluetoothPermissions(permissionLauncher)
                return
            }
        }

        if (bluetoothAdapter?.isEnabled == false) {
            val enableIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            startActivity(enableIntent)
        } else {
            Toast.makeText(this, "Bluetooth is already ON", Toast.LENGTH_SHORT).show()
        }

        updateBluetoothStatus()
    }
}
