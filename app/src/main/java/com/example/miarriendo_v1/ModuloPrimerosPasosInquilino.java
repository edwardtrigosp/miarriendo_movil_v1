package com.example.miarriendo_v1;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Inquilino / Inicio · Sin arriendo · Primeros pasos (682:5456): "Encuentra tu próximo hogar" con 3 pasos y
 * "Buscar en el mapa", la entrada a Buscar. Con una solicitud enviada, los pasos 1 y 2 quedan hechos.
 * Usa el mismo layout que los Primeros pasos del propietario, sin la TipCard.
 */
final class ModuloPrimerosPasosInquilino implements ModuloInicio {

    private static final int PASOS = 3;

    private View vista;

    @Override
    public View crear(LayoutInflater inflater, ViewGroup padre) {
        vista = inflater.inflate(R.layout.modulo_primeros_pasos, padre, false);
        return vista;
    }

    @Override
    public void iniciar(ContextoInicio ctx) {
        ((TextView) vista.findViewById(R.id.tv_title)).setText(R.string.home_tenant_steps_title);
        vista.findViewById(R.id.tip).setVisibility(View.GONE);
        MaterialButton buscar = vista.findViewById(R.id.btn_publish);
        buscar.setText(R.string.home_tenant_steps_button);
        buscar.setOnClickListener(v -> abrirMapa(ctx));
        actualizar(ctx);
    }

    @Override
    public void actualizar(ContextoInicio ctx) {
        boolean solicito = ctx.datos.tieneSolicitudEnviada();
        int hechos = 0;
        hechos += paso(R.id.paso_publicar, R.drawable.ic_map, R.string.home_tenant_steps_search, solicito,
                v -> abrirMapa(ctx));
        hechos += paso(R.id.paso_aceptar, R.drawable.ic_event_available, R.string.home_tenant_steps_request, solicito,
                v -> {
                    if (solicito) {
                        ctx.abrir(MisSolicitudesActivity.class);
                    } else {
                        abrirMapa(ctx);
                    }
                });
        hechos += paso(R.id.paso_cuenta, R.drawable.ic_payments, R.string.home_tenant_steps_pay, false,
                v -> abrirMapa(ctx));
        ((TextView) vista.findViewById(R.id.tv_progress)).setText(
                vista.getContext().getString(R.string.home_first_steps_progress, hechos));
        ((LinearProgressIndicator) vista.findViewById(R.id.barra)).setProgress(hechos * 100 / PASOS);
    }

    private static void abrirMapa(ContextoInicio ctx) {
        ctx.activity.startActivity(new Intent(ctx.activity, InquilinoMapaActivity.class)
                .putExtra(FiltrosActivity.EXTRA_FILTROS, new FiltrosBusqueda()));
    }

    /** @return 1 si el paso está hecho. */
    private int paso(int id, int icono, int texto, boolean hecho, View.OnClickListener alTocar) {
        Context c = vista.getContext();
        View fila = vista.findViewById(id);
        ImageView iv = fila.findViewById(R.id.iv_icon);
        iv.setImageResource(hecho ? R.drawable.ic_task_alt : icono);
        iv.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(c,
                hecho ? R.color.status_on_success : R.color.brand_on_container)));
        TextView etiqueta = fila.findViewById(R.id.tv_label);
        etiqueta.setText(texto);
        fila.setContentDescription(hecho
                ? etiqueta.getText() + ". " + c.getString(R.string.home_first_steps_done) : etiqueta.getText());
        fila.setOnClickListener(alTocar);
        return hecho ? 1 : 0;
    }

    @Override
    public void detener() {
    }
}
