package com.vibes.retrofiltro

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var btnLigar: Button
    private lateinit var btnPermissao: Button
    private lateinit var previa: FilterView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        status = findViewById(R.id.status)
        btnLigar = findViewById(R.id.btnLigar)
        btnPermissao = findViewById(R.id.btnPermissao)

        // Prévia: a mesma película do serviço, só que dentro do app
        val frame = findViewById<FrameLayout>(R.id.previa)
        previa = FilterView(this)
        frame.addView(
            previa,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        previa.configurar(Filtro.porIndice(Prefs.filtro(this)), Prefs.intensidade(this) / 100f)

        // Lista de filtros
        val grupo = findViewById<RadioGroup>(R.id.grupoFiltros)
        var idInicial = View.NO_ID
        Filtro.values().forEachIndexed { i, f ->
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = f.nome
            rb.textSize = 16f
            rb.tag = i
            grupo.addView(rb)
            if (i == Prefs.filtro(this)) idInicial = rb.id
        }
        if (idInicial != View.NO_ID) grupo.check(idInicial)
        grupo.setOnCheckedChangeListener { g, idMarcado ->
            val rb = g.findViewById<RadioButton>(idMarcado) ?: return@setOnCheckedChangeListener
            Prefs.setFiltro(this, rb.tag as Int)
            aplicarMudancas()
        }

        // Intensidade
        val seek = findViewById<SeekBar>(R.id.intensidade)
        seek.progress = Prefs.intensidade(this)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, doUsuario: Boolean) {
                if (doUsuario) {
                    Prefs.setIntensidade(this@MainActivity, p)
                    aplicarMudancas()
                }
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })

        btnPermissao.setOnClickListener { pedirSobreposicao() }
        btnLigar.setOnClickListener { alternarServico() }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        atualizarUi()
    }

    private fun aplicarMudancas() {
        previa.configurar(Filtro.porIndice(Prefs.filtro(this)), Prefs.intensidade(this) / 100f)
        if (OverlayService.rodando) {
            startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_UPDATE))
        }
    }

    private fun pedirSobreposicao() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun alternarServico() {
        if (OverlayService.rodando) {
            Prefs.setAtivo(this, false)
            startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_STOP))
        } else {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Libera o \"Aparecer sobre outros apps\" primeiro", Toast.LENGTH_LONG).show()
                pedirSobreposicao()
                return
            }
            Prefs.setAtivo(this, true)
            startForegroundService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_START))
        }
        btnLigar.postDelayed({ atualizarUi() }, 400)
    }

    private fun atualizarUi() {
        val temPermissao = Settings.canDrawOverlays(this)
        btnPermissao.visibility = if (temPermissao) View.GONE else View.VISIBLE
        status.text = when {
            !temPermissao -> "⚠️ Falta a permissão de sobreposição"
            OverlayService.rodando -> "✅ Filtro rodando — controla pela notificação"
            else -> "⏸️ Filtro desligado"
        }
        btnLigar.text = if (OverlayService.rodando) "Desligar filtro" else "Ligar filtro"
    }
}
