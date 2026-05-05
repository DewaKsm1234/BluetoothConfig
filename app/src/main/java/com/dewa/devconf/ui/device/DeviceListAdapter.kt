package com.dewa.devconf.device

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.RecyclerView
import com.dewa.devconf.R

class DeviceListAdapter(
    private val context: Context,
    private val devices: MutableList<BluetoothDevice>,
    private val onConnectClick: (BluetoothDevice) -> Unit,
    private val onSecondaryClick: (BluetoothDevice) -> Unit,
    private val secondaryText: String = "Pair"
) : RecyclerView.Adapter<DeviceListAdapter.VH>() {

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtName: TextView = itemView.findViewById(R.id.txtDeviceName)
        val txtAddress: TextView = itemView.findViewById(R.id.txtDeviceAddress)
        val btnConnect: Button = itemView.findViewById(R.id.btnConnect)
        val btnPair: Button = itemView.findViewById(R.id.btnPair)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_device, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val device = devices[position]

        val hasPermission = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED

        val name = if (hasPermission || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
            try {
                device.name ?: "Unknown Device"
            } catch (_: SecurityException) {
                "Unknown Device (No Permission)"
            }
        } else {
            "Unknown Device (No Permission)"
        }

        holder.txtName.text = name
        holder.txtAddress.text = device.address

        holder.btnConnect.setOnClickListener { onConnectClick(device) }
        if (secondaryText.isBlank()) {
            holder.btnPair.visibility = View.GONE
        } else {
            holder.btnPair.visibility = View.VISIBLE
            holder.btnPair.text = secondaryText
            holder.btnPair.setOnClickListener { onSecondaryClick(device) }
        }
    }

    override fun getItemCount(): Int = devices.size
}
