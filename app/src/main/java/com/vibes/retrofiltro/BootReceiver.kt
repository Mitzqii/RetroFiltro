package com.vibes.retrofiltro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Se o filtro estava ligado quando o celular desligou, liga de novo no boot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Prefs.ativo(context) || !Settings.canDrawOverlays(context)) return
        runCatching {
            context.startForegroundService(
                Intent(context, OverlayService::class.java).setAction(OverlayService.ACTION_START)
            )
        }
    }
}
