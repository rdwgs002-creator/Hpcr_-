package com.game.greenpathmafia

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

class NetworkManager(
    private val onMessageReceived: (JSONObject) -> Unit,
    private val onConnectionStatus: (Boolean, String) -> Unit
) {
    companion object {
        const val TCP_PORT = 45454
        const val UDP_PORT = 45455
        const val DISCOVERY_MAGIC = "MAFIA_HPC_R_HOST"
    }

    var isHost: Boolean = false
        private set

    @Volatile
    private var running = false
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null
    private val connectedClients = CopyOnWriteArrayList<ClientHandler>()

    fun startHost(hostPlayerName: String) {
        stop()
        isHost = true
        running = true

        // بث وجود الغرفة على الشبكة المحلية (Hotspot / Wi-Fi)
        Thread {
            try {
                udpSocket = DatagramSocket(UDP_PORT).apply {
                    broadcast = true
                    soTimeout = 1000
                }
                val buf = ByteArray(256)
                while (running) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        udpSocket?.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        if (msg.startsWith("FIND_MAFIA_HPC_R")) {
                            val reply = "$DISCOVERY_MAGIC|$hostPlayerName".toByteArray(Charsets.UTF_8)
                            val resp = DatagramPacket(reply, reply.size, packet.address, packet.port)
                            udpSocket?.send(resp)
                        }
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }.start()

        // استقبال اتصال هواتف الأصدقاء
        Thread {
            try {
                serverSocket = ServerSocket(TCP_PORT)
                onConnectionStatus(true, "تم إنشاء الغرفة بنجاح")
                while (running) {
                    val socket = serverSocket?.accept() ?: break
                    val handler = ClientHandler(socket)
                    connectedClients.add(handler)
                    handler.start()
                }
            } catch (e: Exception) {
                if (running) onConnectionStatus(false, "تعذر فتح الغرفة: ${e.message}")
            }
        }.start()
    }

    fun discoverAndJoin(manualIp: String? = null) {
        stop()
        isHost = false
        running = true

        Thread {
            try {
                val targetIp = if (!manualIp.isNullOrBlank()) {
                    manualIp.trim()
                } else {
                    findHostIpViaBroadcast()
                }

                if (targetIp == null) {
                    onConnectionStatus(false, "لم يتم العثور على غرفة؛ تأكد من الاتصال بنقطة اتصال المضيف")
                    running = false
                    return@Thread
                }

                val socket = Socket()
                socket.connect(InetSocketAddress(targetIp, TCP_PORT), 3500)
                clientSocket = socket
                clientWriter = PrintWriter(socket.getOutputStream().writer(Charsets.UTF_8), true)
                onConnectionStatus(true, "تم الانضمام للغرفة ($targetIp)")

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (running) {
                    val line = reader.readLine() ?: break
                    try {
                        onMessageReceived(JSONObject(line))
                    } catch (_: Exception) {
                    }
                }
            } catch (e: Exception) {
                if (running) onConnectionStatus(false, "انقطع الاتصال بالغرفة")
            } finally {
                running = false
            }
        }.start()
    }

    private fun findHostIpViaBroadcast(): String? {
        return try {
            val socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 2500
            }
            val query = "FIND_MAFIA_HPC_R".toByteArray(Charsets.UTF_8)
            val targets = listOf("255.255.255.255", "192.168.43.1", "192.168.49.1")
            for (ip in targets) {
                try {
                    val packet = DatagramPacket(query, query.size, InetAddress.getByName(ip), UDP_PORT)
                    socket.send(packet)
                } catch (_: Exception) {
                }
            }

            val buf = ByteArray(256)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            val text = String(resp.data, 0, resp.length, Charsets.UTF_8)
            socket.close()
            if (text.startsWith(DISCOVERY_MAGIC)) resp.address.hostAddress else null
        } catch (_: Exception) {
            null
        }
    }

    fun sendToHost(json: JSONObject) {
        if (isHost) {
            onMessageReceived(json)
            return
        }
        Thread {
            try {
                clientWriter?.println(json.toString())
            } catch (_: Exception) {
            }
        }.start()
    }

    fun broadcastToClients(json: JSONObject) {
        if (!isHost) return
        val raw = json.toString()
        Thread {
            for (client in connectedClients) {
                client.send(raw)
            }
        }.start()
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
        try { udpSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        connectedClients.forEach { it.close() }
        connectedClients.clear()
        serverSocket = null
        udpSocket = null
        clientSocket = null
        clientWriter = null
    }

    private inner class ClientHandler(private val socket: Socket) : Thread() {
        private val writer = PrintWriter(socket.getOutputStream().writer(Charsets.UTF_8), true)

        override fun run() {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (running) {
                    val line = reader.readLine() ?: break
                    try {
                        onMessageReceived(JSONObject(line))
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            } finally {
                close()
                connectedClients.remove(this)
            }
        }

        fun send(raw: String) {
            try {
                writer.println(raw)
            } catch (_: Exception) {
            }
        }

        fun close() {
            try { socket.close() } catch (_: Exception) {}
        }
    }
}
