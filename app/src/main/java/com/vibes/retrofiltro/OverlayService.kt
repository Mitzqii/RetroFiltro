package com.vibes.retrofiltro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.hardware.input.InputManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Serviço que mantém a "película" por cima de tudo e a notificação com os botões.
 */
class OverlayService : Service() {

    companion object {
        const val ACTION_START = "com.vibes.retrofiltro.START"
        const val ACTION_TOGGLE = "com.vibes.retrofiltro.TOGGLE"
        const val ACTION_NEXT = "com.vibes.retrofiltro.NEXT"
        const val ACTION_UPDATE = "com.vibes.retrofiltro.UPDATE"
        const val ACTION_STOP = "com.vibes.retrofiltro.STOP"
        private const val CANAL = "filtro_retro"
        private const val ID_NOTIF = 1994

        @Volatile
        var rodando = false
            private set
    }

    private lateinit var wm: WindowManager
    private var view: FilterView? = null
    private var visivel = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        val canal = NotificationChannel(CANAL, "Filtro retrô", NotificationManager.IMPORTANCE_LOW)
        canal.description = "Botões para ligar/desligar o filtro"
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                Prefs.setAtivo(this, false)
                removerOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                visivel = !visivel
                view?.visibility = if (visivel) View.VISIBLE else View.GONE
            }
            ACTION_NEXT -> {
                Prefs.setFiltro(this, (Prefs.filtro(this) + 1) % Filtro.values().size)
                visivel = true
                view?.visibility = View.VISIBLE
                aplicarConfig()
            }
            ACTION_UPDATE -> aplicarConfig()
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Primeiro a película aparece, depois a notificação
        // (no Android 15 ter uma sobreposição visível ajuda a poder iniciar em segundo plano).
        if (view == null) adicionarOverlay()

        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID_NOTIF, notificacao(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID_NOTIF, notificacao())
            }
        } catch (e: Exception) {
            removerOverlay()
            stopSelf()
            return START_NOT_STICKY
        }

        rodando = true
        return START_STICKY
    }

    private fun adicionarOverlay() {
        val v = FilterView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or      // toques atravessam
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or  // não rouba teclado
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            lp.fitInsetsTypes = 0
        }
        if (Build.VERSION.SDK_INT >= 31) {
            // Android 12+: se a película for "opaca demais", ele bloqueia os toques.
            // O limite padrão é 0.8, então respeitamos o que o sistema mandar.
            lp.alpha = getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
        }
        wm.addView(v, lp)
        view = v
        aplicarConfig()
    }

    private fun aplicarConfig() {
        view?.configurar(Filtro.porIndice(Prefs.filtro(this)), Prefs.intensidade(this) / 100f)
        if (rodando) getSystemService(NotificationManager::class.java).notify(ID_NOTIF, notificacao())
    }

    private fun removerOverlay() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    private fun notificacao(): Notification {
        val f = Filtro.porIndice(Prefs.filtro(this))
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val b = Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(f.nome)
            .setContentText(if (visivel) "Ligado — sua tela voltou pra 1994" else "Pausado")
            .setOngoing(true)
            .setContentIntent(abrir)
            .addAction(acao(if (visivel) "Desligar" else "Ligar", ACTION_TOGGLE, 1))
            .addAction(acao("Próximo filtro", ACTION_NEXT, 2))
            .addAction(acao("Sair", ACTION_STOP, 3))
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return b.build()
    }

    private fun acao(titulo: String, action: String, req: Int): Notification.Action {
        val pi = PendingIntent.getService(
            this, req,
            Intent(this, OverlayService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat), titulo, pi).build()
    }

    override fun onDestroy() {
        removerOverlay()
        rodando = false
        super.onDestroy()
    }
}
