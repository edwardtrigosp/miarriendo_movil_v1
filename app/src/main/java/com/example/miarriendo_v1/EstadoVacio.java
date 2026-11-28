package com.example.miarriendo_v1;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

/** Llena una vista {@code view_estado_vacio} (Figma: EstadoVacío 623:2551). */
final class EstadoVacio {

    private EstadoVacio() {
    }

    static void llenar(View vista, @DrawableRes int icono, @StringRes int titulo, @StringRes int texto) {
        ((ImageView) vista.findViewById(R.id.iv_empty)).setImageResource(icono);
        ((TextView) vista.findViewById(R.id.tv_empty_title)).setText(titulo);
        ((TextView) vista.findViewById(R.id.tv_empty_text)).setText(texto);
    }

    static void accion(View vista, @StringRes int texto, View.OnClickListener alTocar) {
        TextView boton = vista.findViewById(R.id.btn_empty);
        boton.setText(texto);
        boton.setVisibility(View.VISIBLE);
        boton.setOnClickListener(alTocar);
    }
}
