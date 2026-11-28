package com.example.miarriendo_v1;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

/**
 * Hoja de filtros · Rango de precio (675:5775): una barra por tramo de precio con cuántas casas hay. Las barras dentro
 * del rango elegido van en brand/accent-soft; las de fuera, en brand/container al 60 %. Los rellenos laterales los
 * pone quien la usa para que las barras queden sobre la pista del slider.
 */
public class HistogramaPrecios extends View {

    private final Paint dentro = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fuera = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path barra = new Path();
    private final RectF caja = new RectF();
    private int[] cuentas = new int[16];
    private float desde = 0f, hasta = 1f;

    public HistogramaPrecios(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        dentro.setColor(ContextCompat.getColor(context, R.color.brand_accent_soft));
        fuera.setColor(ContextCompat.getColor(context, R.color.brand_container));
        fuera.setAlpha(153);
    }

    void setCuentas(int[] cuentas) {
        this.cuentas = cuentas;
        invalidate();
    }

    /** Rango elegido como fracción de la pista (0 = mínimo, 1 = máximo). */
    void setRango(float desde, float hasta) {
        this.desde = desde;
        this.hasta = hasta;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int n = cuentas.length;
        if (n == 0) {
            return;
        }
        float d = getResources().getDisplayMetrics().density;
        float izquierda = getPaddingLeft();
        float ancho = getWidth() - izquierda - getPaddingRight();
        float alto = getHeight();
        float hueco = 4 * d;
        float anchoBarra = (ancho - hueco * (n - 1)) / n;
        float radio = 3 * d;
        int maximo = 1;
        for (int c : cuentas) {
            maximo = Math.max(maximo, c);
        }
        for (int i = 0; i < n; i++) {
            float x = izquierda + i * (anchoBarra + hueco);
            float h = Math.max(2 * d, alto * cuentas[i] / maximo);
            float medio = (i + 0.5f) / n;
            caja.set(x, alto - h, x + anchoBarra, alto);
            barra.reset();
            barra.addRoundRect(caja, new float[]{radio, radio, radio, radio, 0, 0, 0, 0}, Path.Direction.CW);
            canvas.drawPath(barra, medio >= desde && medio <= hasta ? dentro : fuera);
        }
    }
}
