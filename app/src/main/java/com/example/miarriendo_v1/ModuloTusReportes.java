package com.example.miarriendo_v1;

import android.content.Context;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * "Tus reportes" en el inicio del inquilino con arriendo (615:2279): los últimos {@link #MAXIMO} daños que
 * envió, con chip "Enviado" o "Resuelto". Sin reportes no se dibuja.
 */
final class ModuloTusReportes implements ModuloInicio {

    private static final int MAXIMO = 3;

    private View vista;

    @Override
    public View crear(LayoutInflater inflater, ViewGroup padre) {
        vista = inflater.inflate(R.layout.modulo_tus_reportes, padre, false);
        return vista;
    }

    @Override
    public void iniciar(ContextoInicio ctx) {
        actualizar(ctx);
    }

    @Override
    public void actualizar(ContextoInicio ctx) {
        List<ReporteDano> reportes = new ArrayList<>(ctx.datos.reportes);
        reportes.sort((a, b) -> Long.compare(b.creadoEn, a.creadoEn));
        vista.setVisibility(reportes.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout lista = vista.findViewById(R.id.lista_reportes);
        lista.removeAllViews();
        int separacion = vista.getResources().getDimensionPixelSize(R.dimen.spacing_xs);
        for (ReporteDano r : reportes.subList(0, Math.min(reportes.size(), MAXIMO))) {
            View fila = LayoutInflater.from(lista.getContext()).inflate(R.layout.item_solicitud, lista, false);
            ((TextView) fila.findViewById(R.id.tv_title)).setText(r.descripcion);
            ((TextView) fila.findViewById(R.id.tv_time)).setText(cuando(lista.getContext(), r));
            StatusChipView.aplicar(fila.findViewById(R.id.tv_status),
                    r.abierto() ? StatusChipView.Tipo.INFO : StatusChipView.Tipo.EXITO,
                    lista.getContext().getString(r.abierto()
                            ? R.string.home_report_status_sent : R.string.home_report_status_solved));
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) fila.getLayoutParams();
            lp.topMargin = separacion;
            lista.addView(fila, lp);
        }
    }

    /** "Enviado hoy · Agua o tuberías" */
    private static String cuando(Context c, ReporteDano r) {
        String categoria = ModuloPendientes.categoria(c, r.categoria);
        if (DateUtils.isToday(r.creadoEn)) {
            return c.getString(R.string.home_report_sent_today, categoria);
        }
        if (DateUtils.isToday(r.creadoEn + DateUtils.DAY_IN_MILLIS)) {
            return c.getString(R.string.home_report_sent_yesterday, categoria);
        }
        return c.getString(R.string.home_report_sent_date, Formato.fechaCorta(c, r.creadoEn), categoria);
    }

    @Override
    public void detener() {
    }
}
