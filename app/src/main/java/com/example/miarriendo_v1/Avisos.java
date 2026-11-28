package com.example.miarriendo_v1;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.google.android.material.snackbar.Snackbar;

import java.util.function.Consumer;

/**
 * Confirmación breve (Figma: Snackbar 615:2278). Con {@link #dejar} se muestra en la pantalla que quede a la
 * vista después de cerrar la actual; {@link MiArriendoApp} la saca al reanudarla.
 */
final class Avisos {

    static final int DURACION_CON_ACCION_MS = 8000;

    private static CharSequence mensaje;
    private static int textoAccion;
    private static Consumer<Activity> alTocar;

    private Avisos() {
    }

    static void dejar(CharSequence texto) {
        dejar(texto, 0, null);
    }

    static void dejar(CharSequence texto, @StringRes int accion, Consumer<Activity> alElegir) {
        mensaje = texto;
        textoAccion = accion;
        alTocar = alElegir;
    }

    static void mostrarPendiente(Activity activity) {
        if (mensaje == null || activity instanceof SplashActivity) {
            return;
        }
        mostrar(activity, mensaje, textoAccion, alTocar);
        mensaje = null;
        alTocar = null;
    }

    static void mostrar(Activity activity, CharSequence texto, @StringRes int accion, Consumer<Activity> alElegir) {
        View raiz = activity.findViewById(android.R.id.content);
        Snackbar aviso = Snackbar.make(raiz, texto,
                alElegir == null ? Snackbar.LENGTH_LONG : DURACION_CON_ACCION_MS);
        int resalte = ContextCompat.getColor(activity, R.color.brand_inverse_primary);
        aviso.setBackgroundTint(ContextCompat.getColor(activity, R.color.surface_inverse));
        aviso.setTextColor(ContextCompat.getColor(activity, R.color.text_on_inverse));
        aviso.setActionTextColor(resalte);
        TextView vista = aviso.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        vista.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_task_alt, 0, 0, 0);
        vista.setCompoundDrawableTintList(ColorStateList.valueOf(resalte));
        vista.setCompoundDrawablePadding(activity.getResources().getDimensionPixelSize(R.dimen.spacing_xs));
        if (alElegir != null) {
            aviso.setAction(accion, v -> alElegir.accept(activity));
        }
        aviso.show();
    }
}
