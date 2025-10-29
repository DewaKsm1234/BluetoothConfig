package com.dewa.devconf.utils

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.ActivityCompat

object PermissionUtils {

    // 🪄 Permissions for Android below API 31
    private val bluetoothPermissionsBelowS = arrayOf(
        Manifest.permission.BLUETOOTH,
        Manifest.permission.BLUETOOTH_ADMIN,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    // 🧩 Permissions for Android 12+ (API 31 and above)
    private val bluetoothPermissionsAboveS = arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    /**
     * ✅ Returns the correct permission list based on the Android version
     */
    fun getRequiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bluetoothPermissionsAboveS
        } else {
            bluetoothPermissionsBelowS
        }
    }

    fun hasBluetoothPermissions(activity: Activity): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }
//fun hasBluetoothPermissions(context: Context): Boolean {
//    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
//        arrayOf(
//            Manifest.permission.BLUETOOTH_CONNECT,
//            Manifest.permission.BLUETOOTH_SCAN
//        )
//    } else {
//        arrayOf(
//            Manifest.permission.BLUETOOTH,
//            Manifest.permission.BLUETOOTH_ADMIN,
//            Manifest.permission.ACCESS_FINE_LOCATION
//        )
//    }
//
//    return permissions.all {
//        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
//    }
//}



    fun requestBluetoothPermissions(launcher: ActivityResultLauncher<Array<String>>) {
        launcher.launch(getRequiredBluetoothPermissions())
    }

    fun onPermissionResult(allGranted: Boolean, activity: Activity) {
        Toast.makeText(
            activity,
            if (allGranted) "Permissions granted ✅" else "Permissions denied ❌",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun enableBluetoothIfNeeded(activity: Activity) {
        val bluetoothManager = activity.getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager.adapter ?: return

        if (!adapter.isEnabled) {
            if (ActivityCompat.checkSelfPermission(
                    activity,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S
            ) {
                try {
                    val enableIntent = Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)
                    activity.startActivity(enableIntent)
                } catch (e: SecurityException) {
                    e.printStackTrace()
                }
            } else {
                Toast.makeText(activity, "Bluetooth connect permission not granted", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun cancelDiscoverySafe(activity: Activity) {
        val bluetoothManager = activity.getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager.adapter ?: return

        if (ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        ) {
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
            } catch (e: SecurityException) {
                e.printStackTrace()
            }
        }
    }

    fun startDiscoverySafe(activity: Activity): Boolean {
        val bluetoothManager = activity.getSystemService(BluetoothManager::class.java)
        val adapter = bluetoothManager.adapter ?: run {
            Log.e("PermissionUtils", "Bluetooth adapter not available.")
            return false
        }

        val hasScanPermission =
            ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        val hasConnectPermission =
            ActivityCompat.checkSelfPermission(activity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

        Log.d("PermissionUtils", "Bluetooth enabled: ${adapter.isEnabled}")
        Log.d("PermissionUtils", "SCAN permission: $hasScanPermission, CONNECT permission: $hasConnectPermission")

        if (hasScanPermission || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                val started = adapter.startDiscovery()
                Log.d("PermissionUtils", "startDiscovery() returned: $started")
                return started
            } catch (e: SecurityException) {
                Log.e("PermissionUtils", "SecurityException: ${e.message}")
            }
        } else {
            Log.w("PermissionUtils", "Missing BLUETOOTH_SCAN permission — cannot start discovery.")
        }
        return false
    }

    /** 🧠 Safe helper to check a single permission quickly */
    fun checkPermission(activity: Activity, permission: String): Boolean {
        return ActivityCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
    }
}
