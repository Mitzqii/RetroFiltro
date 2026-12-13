package com.vibes.retrofiltro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.hypot
import kotlin.random.Random

/**
 * A "película" transparente que fica por cima da tela.
 * Ela não mexe nos pixels dos outros apps (o Android não deixa):
 * só desenha camadas semi-transparentes por cima — scanlines, chiado, cor, vinheta.
 */
class FilterView(context: Context) : View(context) {

    private var filtro = Filtro.CRT
    private var k = 0.7f // intensidade 0..1
    private val inicio = SystemClock.elapsedRealtime()
    private val dens = resources.displayMetrics.density

    private val pScan = Paint()
    private val pGrade = Paint()
    private val pVinheta = Paint()
    private val pBarra = Paint()
    private val pRuido = Paint().apply { isFilterBitmap = false }
    private val pLinha = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        color = Color.WHITE
        setShadowLayer(4f, 2f, 2f, Color.BLACK)
    }

    private val ruidos: List<BitmapShader> = List(4) {
        BitmapShader(gerarRuido(160, 160), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
    private val mRuido = Matrix()
    private val riscos = mutableListOf<FloatArray>() // [x, quadros restantes]

    private var w = 0
    private var h = 0

    fun configurar(f: Filtro, intensidade: Float) {
        filtro = f
        k = intensidade.coerceIn(0f, 1f)
        prepararShaders()
        invalidate()
    }

    override fun onSizeChanged(nw: Int, nh: Int, ow: Int, oh: Int) {
        w = nw
        h = nh
        prepararShaders()
    }

    private fun prepararShaders() {
        if (w == 0 || h == 0) return

        // Scanlines: listras horizontais escuras repetidas
        val periodo = (dens * 1.5f).toInt().coerceAtLeast(3)
        val scan = Bitmap.createBitmap(1, periodo, Bitmap.Config.ARGB_8888)
        for (y in 0 until periodo) {
            scan.setPixel(0, y, if (y >= periodo / 2) Color.BLACK else Color.TRANSPARENT)
        }
        pScan.shader = BitmapShader(scan, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)

        // Grade: no Game Boy é a malha do LCD; no CRT são os fósforos R G B
        pGrade.shader = if (filtro == Filtro.GAMEBOY) {
            val c = (dens * 3f).toInt().coerceAtLeast(3)
            val b = Bitmap.createBitmap(c, c, Bitmap.Config.ARGB_8888)
            for (x in 0 until c) for (y in 0 until c) {
                b.setPixel(x, y, if (x == c - 1 || y == c - 1) Color.rgb(15, 56, 15) else Color.TRANSPARENT)
            }
            BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        } else {
            val b = Bitmap.createBitmap(3, 1, Bitmap.Config.ARGB_8888)
            b.setPixel(0, 0, Color.RED)
            b.setPixel(1, 0, Color.GREEN)
            b.setPixel(2, 0, Color.BLUE)
            BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }

        // Vinheta: bordas escurecidas, tipo tubo de TV
        val raio = hypot(w.toFloat(), h.toFloat()) / 2f
        val borda = if (filtro == Filtro.FILME) 235 else 180
        pVinheta.shader = RadialGradient(
            w / 2f, h / 2f, raio,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(borda, 0, 0, 0)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        // Barra de varredura que desce devagar no CRT
        pBarra.shader = LinearGradient(
            0f, 0f, 0f, h * 0.12f,
            intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP
        )
    }

    private fun gerarRuido(lw: Int, lh: Int): Bitmap {
        val px = IntArray(lw * lh) {
            val v = Random.nextInt(256)
            Color.argb(Random.nextInt(256), v, v, v)
        }
        return Bitmap.createBitmap(px, lw, lh, Bitmap.Config.ARGB_8888)
    }

    /** Converte "quanto do efeito" (0..1) em alpha (0..255), já multiplicado pela intensidade. */
    private fun a(x: Float): Int = (x * k * 255f).toInt().coerceIn(0, 255)

    private fun cheio(c: Canvas, p: Paint) = c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)

    private fun ruido(c: Canvas, alpha: Int, topo: Float = 0f, base: Float = h.toFloat()) {
        val sh = ruidos[Random.nextInt(ruidos.size)]
        val s = dens * 1.2f
        mRuido.setScale(s, s)
        mRuido.postTranslate(Random.nextFloat() * 300f, Random.nextFloat() * 300f)
        sh.setLocalMatrix(mRuido)
        pRuido.shader = sh
        pRuido.alpha = alpha
        c.drawRect(0f, topo, w.toFloat(), base, pRuido)
    }

    override fun onDraw(c: Canvas) {
        if (w == 0 || h == 0) return
        val t = (SystemClock.elapsedRealtime() - inicio) / 1000f
        when (filtro) {
            Filtro.CRT -> crt(c, t)
            Filtro.VHS -> vhs(c, t)
            Filtro.FOSFORO -> fosforo(c)
            Filtro.GAMEBOY -> gameboy(c)
            Filtro.FILME -> filme(c)
        }
        // ~30 quadros por segundo. Quando a view está escondida, isso para sozinho.
        postInvalidateDelayed(33)
    }

    private fun crt(c: Canvas, t: Float) {
        pGrade.alpha = a(0.14f); cheio(c, pGrade)
        pScan.alpha = a(0.45f); cheio(c, pScan)

        val barraH = h * 0.12f
        val y = ((t * 0.2f) % 1.3f) * h - barraH
        c.save()
        c.translate(0f, y)
        pBarra.alpha = a(0.07f)
        c.drawRect(0f, 0f, w.toFloat(), barraH, pBarra)
        c.restore()

        if (Random.nextFloat() < 0.15f) c.drawColor(Color.argb(a(Random.nextFloat() * 0.06f), 0, 0, 0))
        pVinheta.alpha = a(1f); cheio(c, pVinheta)
    }

    private fun vhs(c: Canvas, t: Float) {
        c.drawColor(Color.argb(a(0.10f), 60, 0, 90)) // cor "lavada" de fita gasta
        pScan.alpha = a(0.30f); cheio(c, pScan)
        ruido(c, a(0.22f))

        // Faixa de tracking descendo (o famoso "ajusta o tracking aí!")
        val fh = h * 0.07f
        val fy = ((t * 0.08f) % 1.3f) * h - fh
        ruido(c, a(0.85f), fy, fy + fh)

        // Riscos brancos aleatórios
        pLinha.color = Color.WHITE
        repeat(Random.nextInt(4)) {
            pLinha.alpha = a(Random.nextFloat() * 0.5f)
            val ly = Random.nextFloat() * h
            val lx = Random.nextFloat() * w
            c.drawRect(lx, ly, lx + Random.nextFloat() * w * 0.5f, ly + dens, pLinha)
        }

        pVinheta.alpha = a(0.7f); cheio(c, pVinheta)

        // OSD do videocassete
        val m = 22f * dens
        pTexto.textSize = 18f * dens
        pTexto.alpha = 230
        c.drawText("▶ PLAY", m, 56f * dens, pTexto)
        val s = t.toInt()
        val contador = String.format("SP %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
        c.drawText(contador, m, h - 72f * dens, pTexto)
    }

    private fun fosforo(c: Canvas) {
        c.drawColor(Color.argb(a(0.35f), 0, 255, 80))
        pScan.alpha = a(0.5f); cheio(c, pScan)
        if (Random.nextFloat() < 0.1f) c.drawColor(Color.argb(a(0.05f), 0, 40, 0))
        pVinheta.alpha = a(1f); cheio(c, pVinheta)
    }

    private fun gameboy(c: Canvas) {
        c.drawColor(Color.argb(a(0.40f), 139, 172, 15))
        pGrade.alpha = a(0.55f); cheio(c, pGrade)
        pVinheta.alpha = a(0.35f); cheio(c, pVinheta)
    }

    private fun filme(c: Canvas) {
        c.drawColor(Color.argb(a(0.30f), 112, 66, 20)) // sépia
        ruido(c, a(0.18f))
        c.drawColor(Color.argb(a(Random.nextFloat() * 0.10f), 0, 0, 0)) // tremulação do projetor

        // Riscos verticais na película
        if (Random.nextFloat() < 0.08f) {
            riscos.add(floatArrayOf(Random.nextFloat() * w, (3 + Random.nextInt(12)).toFloat()))
        }
        val iter = riscos.iterator()
        while (iter.hasNext()) {
            val r = iter.next()
            pLinha.color = Color.rgb(30, 20, 10)
            pLinha.alpha = a(0.5f)
            c.drawRect(r[0], 0f, r[0] + dens * 0.8f, h.toFloat(), pLinha)
            r[0] += (Random.nextFloat() - 0.5f) * 4f
            r[1] -= 1f
            if (r[1] <= 0f) iter.remove()
        }

        // Poeirinha
        repeat(Random.nextInt(3)) {
            pLinha.color = Color.rgb(20, 12, 5)
            pLinha.alpha = a(0.6f)
            c.drawCircle(Random.nextFloat() * w, Random.nextFloat() * h, dens * (1f + Random.nextFloat() * 2f), pLinha)
        }

        pVinheta.alpha = a(1f); cheio(c, pVinheta)
    }
}
