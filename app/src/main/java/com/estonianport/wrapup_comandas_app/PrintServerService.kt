package com.estonianport.wrapup_comandas_app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.sunmi.peripheral.printer.InnerPrinterCallback
import com.sunmi.peripheral.printer.InnerPrinterManager
import com.sunmi.peripheral.printer.InnerResultCallback
import com.sunmi.peripheral.printer.SunmiPrinterService
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import kotlin.concurrent.thread

class PrintServerService : Service() {

    companion object {
        const val CHANNEL_ID = "wrapup_print_server_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.estonianport.wrapup_comandas_app.ACTION_STOP"
        const val PORT = 9100

        @Volatile
        var isRunning: Boolean = false

        @Volatile
        var isPrinterConnected: Boolean = false

        @Volatile
        var lastMessage: String = "Servicio detenido"

        @Volatile
        var onStateChanged: (() -> Unit)? = null

        fun obtenerIpLocal(): String {
            return try {
                NetworkInterface.getNetworkInterfaces().toList()
                    .flatMap { it.inetAddresses.toList() }
                    .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                    ?.hostAddress ?: "Sin Wi-Fi"
            } catch (_: Exception) {
                "Sin Wi-Fi"
            }
        }
    }

    private var printerService: SunmiPrinterService? = null
    private var serverSocket: ServerSocket? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var socketLoopRunning = false

    private val printerCallback = object : InnerPrinterCallback() {
        override fun onConnected(service: SunmiPrinterService?) {
            printerService = service
            isPrinterConnected = true
            actualizarEstado("Impresora conectada")
            iniciarServidor()
        }

        override fun onDisconnected() {
            printerService = null
            isPrinterConnected = false
            actualizarEstado("Impresora desconectada")
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        crearCanalNotificacion()
        adquirirWakeLock()
        iniciarEnPrimerPlano("Conectando con la impresora...")
        notificarUI()

        try {
            InnerPrinterManager.getInstance().bindService(this, printerCallback)
        } catch (e: Exception) {
            isPrinterConnected = false
            actualizarEstado("Error Sunmi: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun iniciarEnPrimerPlano(textoNotificacion: String) {
        val notification = construirNotificacion(textoNotificacion)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun construirNotificacion(texto: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WrapUp Comandas")
            .setContentText("$texto • ${obtenerIpLocal()}:$PORT")
            .setSmallIcon(R.drawable.ic_printer)
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .build()
    }

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Servidor de impresión WrapUp",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene activo el puerto $PORT para recibir comandas"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun adquirirWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "WrapUpComandas::PrintServerWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun iniciarServidor() {
        if (socketLoopRunning) return
        socketLoopRunning = true

        thread {
            try {
                serverSocket = ServerSocket(PORT)
                while (socketLoopRunning) {
                    val client = serverSocket?.accept() ?: break
                    thread {
                        try {
                            val input = client.getInputStream()
                            val buffer = ByteArrayOutputStream()
                            val chunk = ByteArray(4096)
                            var bytesRead: Int
                            while (input.read(chunk).also { bytesRead = it } != -1) {
                                buffer.write(chunk, 0, bytesRead)
                            }
                            client.close()

                            val rawData = buffer.toByteArray()
                            if (rawData.isNotEmpty()) {
                                imprimirRaw(rawData)
                            }
                        } catch (e: Exception) {
                            actualizarEstado("Error leyendo datos: ${e.message}")
                        }
                    }
                }
            } catch (e: Exception) {
                if (socketLoopRunning) {
                    actualizarEstado("Error en puerto $PORT")
                }
            }
        }
    }

    private fun imprimirRaw(data: ByteArray) {
        val service = printerService ?: run {
            actualizarEstado("Impresora no disponible")
            return
        }
        try {
            service.sendRAWData(data, object : InnerResultCallback() {
                override fun onRunResult(isSuccess: Boolean) {
                    actualizarEstado(
                        if (isSuccess) "Comanda impresa OK"
                        else "Error al imprimir"
                    )
                }

                override fun onReturnString(result: String?) {}
                override fun onRaiseException(code: Int, msg: String?) {
                    actualizarEstado("Error impresora ($code)")
                }

                override fun onPrintResult(code: Int, msg: String?) {}
            })
        } catch (e: Exception) {
            actualizarEstado("Error sendRAWData: ${e.message}")
        }
    }

    private fun actualizarEstado(msg: String) {
        lastMessage = msg
        notificarUI()

        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, construirNotificacion(msg))
    }

    private fun notificarUI() {
        onStateChanged?.invoke()
    }

    override fun onDestroy() {
        socketLoopRunning = false
        isRunning = false
        isPrinterConnected = false
        lastMessage = "Servicio detenido"

        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        try {
            InnerPrinterManager.getInstance().unBindService(this, printerCallback)
        } catch (_: Exception) {}
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}

        notificarUI()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
