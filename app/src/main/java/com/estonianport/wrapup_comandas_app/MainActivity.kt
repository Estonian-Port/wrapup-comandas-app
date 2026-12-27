package com.estonianport.wrapup_comandas_app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusDot: TextView
    private lateinit var txtPrinterState: TextView
    private lateinit var txtSubInfo: TextView
    private lateinit var btnToggle: Button
    private lateinit var txtIpPort: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#F5F6F8"))
            setPadding(48, 80, 48, 64)
        }

        // --- CARD SUPERIOR: Estado de la impresora ---
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(40, 44, 40, 44)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 32f
                setStroke(2, Color.parseColor("#E0E3E8"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            elevation = 6f
        }

        val imgIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_printer)
            layoutParams = LinearLayout.LayoutParams(140, 140).apply {
                bottomMargin = 20
            }
        }
        card.addView(imgIcon)

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        statusDot = TextView(this).apply {
            text = "● "
            textSize = 16f
            setTextColor(Color.parseColor("#9E9E9E"))
        }
        statusRow.addView(statusDot)

        txtPrinterState = TextView(this).apply {
            text = "Impresora desconectada"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#212121"))
        }
        statusRow.addView(txtPrinterState)
        card.addView(statusRow)

        txtSubInfo = TextView(this).apply {
            text = "Tocá Iniciar para activar el servidor"
            textSize = 14f
            setTextColor(Color.parseColor("#666666"))
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 0)
        }
        card.addView(txtSubInfo)

        root.addView(card)

        // --- ESPACIADOR SUPERIOR ---
        root.addView(LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(1, 0, 1f)
        })

        // --- BOTÓN ÚNICO CENTRADO (Iniciar / Detener) ---
        btnToggle = Button(this).apply {
            text = "INICIAR"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                160
            )
            setOnClickListener {
                if (PrintServerService.isRunning) {
                    detenerServicio()
                } else {
                    iniciarServicio()
                }
            }
        }
        root.addView(btnToggle)

        // --- ESPACIADOR INFERIOR ---
        root.addView(LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(1, 0, 1f)
        })

        // --- INFO DE IP Y PUERTO ABAJO ---
        val footerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 24, 32, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EAECEF"))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val lblRed = TextView(this).apply {
            text = "Dirección del servidor"
            textSize = 12f
            setTextColor(Color.parseColor("#666666"))
        }
        footerCard.addView(lblRed)

        txtIpPort = TextView(this).apply {
            text = "${PrintServerService.obtenerIpLocal()}:${PrintServerService.PORT}"
            textSize = 18f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(Color.parseColor("#212121"))
            setPadding(0, 6, 0, 0)
        }
        footerCard.addView(txtIpPort)

        root.addView(footerCard)

        setContentView(root)

        PrintServerService.onStateChanged = {
            runOnUiThread { actualizarUI() }
        }

        pedirPermisoNotificacionesSiHaceFalta()
        actualizarUI()
    }

    override fun onResume() {
        super.onResume()
        actualizarUI()
    }

    private fun actualizarUI() {
        val ipPort = "${PrintServerService.obtenerIpLocal()}:${PrintServerService.PORT}"
        txtIpPort.text = ipPort

        if (PrintServerService.isRunning) {
            btnToggle.text = "Detener"
            btnToggle.background = GradientDrawable().apply {
                setColor(Color.parseColor("#D32F2F"))
                cornerRadius = 32f
            }

            if (PrintServerService.isPrinterConnected) {
                statusDot.setTextColor(Color.parseColor("#2E7D32"))
                txtPrinterState.text = "Impresora conectada"
            } else {
                statusDot.setTextColor(Color.parseColor("#F57C00"))
                txtPrinterState.text = "Conectando impresora..."
            }
            txtSubInfo.text = PrintServerService.lastMessage
        } else {
            btnToggle.text = "Iniciar"
            btnToggle.background = GradientDrawable().apply {
                setColor(Color.parseColor("#2E7D32"))
                cornerRadius = 32f
            }
            statusDot.setTextColor(Color.parseColor("#9E9E9E"))
            txtPrinterState.text = "Servidor detenido"
            txtSubInfo.text = "Tocá Iniciar para escuchar comandas"
        }
    }

    private fun iniciarServicio() {
        val serviceIntent = Intent(this, PrintServerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun detenerServicio() {
        val stopIntent = Intent(this, PrintServerService::class.java).apply {
            action = PrintServerService.ACTION_STOP
        }
        startService(stopIntent)
    }

    private fun pedirPermisoNotificacionesSiHaceFalta() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }
    }

    override fun onDestroy() {
        PrintServerService.onStateChanged = null
        super.onDestroy()
    }
}
