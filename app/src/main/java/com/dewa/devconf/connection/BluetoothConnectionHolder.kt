package com.dewa.devconf.connection

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.util.UUID

object BluetoothConnectionHolder {

    private var socket: BluetoothSocket? = null
    private var deviceAddress: String? = null

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @Synchronized
    fun getSocket(): BluetoothSocket? = socket

    @Synchronized
    fun getDeviceAddress(): String? = deviceAddress

    @Synchronized
    fun isConnected(): Boolean = socket?.isConnected == true

    @Synchronized
    fun setSocket(connectedSocket: BluetoothSocket?, address: String?) {
        socket = connectedSocket
        deviceAddress = address
    }

    @Synchronized
    fun connect(device: BluetoothDevice): BluetoothSocket {
        val existing = socket
        if (existing != null && existing.isConnected && device.address == deviceAddress) {
            return existing
        }
        try {
            existing?.close()
        } catch (_: IOException) {}

        val newSocket = device.createRfcommSocketToServiceRecord(sppUuid)
        newSocket.connect()
        socket = newSocket
        deviceAddress = device.address
        return newSocket
    }

    @Synchronized
    fun disconnect() {
        try {
            socket?.close()
        } catch (_: IOException) {}
        socket = null
        deviceAddress = null
    }
}


