package com.example.miarriendo_v1;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec;
import com.google.android.material.progressindicator.IndeterminateDrawable;

/**
 * Figma: Sin conexión a internet (784:1652). Cubre toda la pantalla y no se puede cerrar: la quita
 * {@link MiArriendoApp} cuando vuelve la red, y la pantalla de debajo queda como estaba.
 */
final class SinConexionDialog extends Dialog {

    /** Tiempo que se ve "Conectando…" antes de responder al botón Reintentar. */
    private static final long REVISION_MS = 1500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private IndeterminateDrawable<CircularProgressIndicatorSpec> spinner;
    private MaterialButton reintentar;
    private TextView texto;

    SinConexionDialog(Activity activity) {
        super(activity, R.style.Theme_Miarriendo_SinConexion);
        setCancelable(false);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_sin_conexion);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        CircularProgressIndicatorSpec spec = new CircularProgressIndicatorSpec(getContext(), null, 0,
                com.google.android.material.R.style.Widget_Material3_CircularProgressIndicator_ExtraSmall);
        spec.indicatorColors = new int[]{ContextCompat.getColor(getContext(), R.color.brand_on_primary)};
        spec.trackColor = Color.TRANSPARENT;
        spinner = IndeterminateDrawable.createCircularDrawable(getContext(), spec);
        texto = findViewById(R.id.tv_offline_text);
        reintentar = findViewById(R.id.btn_retry);
        reintentar.setOnClickListener(v -> {
            mostrarRevisando(true);
            handler.postDelayed(() -> {
                if (Conexion.hayInternet(getContext())) {
                    dismiss();
                } else {
                    mostrarRevisando(false);
                }
            }, REVISION_MS);
        });
    }

    /** PrimaryButton Estado=Cargando: spinner + "Conectando…", sin volver a tocarlo. */
    private void mostrarRevisando(boolean revisando) {
        texto.setText(revisando ? R.string.offline_checking_text : R.string.offline_text);
        reintentar.setClickable(!revisando);
        reintentar.setText(revisando ? R.string.offline_connecting : R.string.offline_retry);
        reintentar.setIcon(revisando ? spinner : null);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
    }
}
