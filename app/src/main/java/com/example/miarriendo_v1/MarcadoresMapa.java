package com.example.miarriendo_v1;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;

/**
 * Dibuja los marcadores del mapa: el pin de cada propiedad, una casita con el precio corto y su punta (Figma: Mapa /
 * Pin de precio, Normal y Seleccionado), y "Tu ubicación", una persona dentro de un círculo morado.
 * El nombre no va en el pin: se ve en la tarjeta al seleccionarlo.
 */
final class MarcadoresMapa {

    /** Imagen del marcador y el punto de ella que cae sobre la coordenada (la punta del pin). */
    static final class Pin {
        final BitmapDescriptor icono;
        final float anclaX, anclaY;

        Pin(BitmapDescriptor icono, float anclaX, float anclaY) {
            this.icono = icono;
            this.anclaX = anclaX;
            this.anclaY = anclaY;
        }
    }

    private MarcadoresMapa() {
    }

    /** Solo se puede llamar cuando el mapa ya está listo (BitmapDescriptorFactory lo exige). */
    @SuppressLint("InflateParams")
    static Pin crear(Context context, Propiedad p, boolean seleccionada) {
        View vista = LayoutInflater.from(context).inflate(R.layout.view_map_pin, null, false);
        View chip = vista.findViewById(R.id.chip);
        ImageView casita = vista.findViewById(R.id.iv_house);
        TextView precio = vista.findViewById(R.id.tv_chip);
        ImageView punta = vista.findViewById(R.id.iv_tip);
        float densidad = context.getResources().getDisplayMetrics().density;

        precio.setText(Formato.precioCorto(p.precio));
        int fondo = ContextCompat.getColor(context, seleccionada ? R.color.brand_primary : R.color.surface_default);
        if (seleccionada) {
            // Seleccionado: morado, más grande y con más sombra.
            int blanco = ContextCompat.getColor(context, R.color.brand_on_primary);
            chip.setBackgroundResource(R.drawable.bg_map_pin_chip_selected);
            chip.setPadding(Math.round(14 * densidad), Math.round(8 * densidad), Math.round(14 * densidad), Math.round(8 * densidad));
            precio.setTextColor(blanco);
            precio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            casita.setImageTintList(ColorStateList.valueOf(blanco));
            casita.getLayoutParams().width = Math.round(16 * densidad);
            casita.getLayoutParams().height = Math.round(16 * densidad);
            punta.setImageTintList(ColorStateList.valueOf(fondo));
        }

        vista.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int ancho = vista.getMeasuredWidth();
        int alto = vista.getMeasuredHeight();
        vista.layout(0, 0, ancho, alto);

        Bitmap bitmap = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        // Sombra (0 2 3 al 14 %; seleccionado 0 2 5 al 25 %): las elevaciones no se dibujan sobre un bitmap.
        Paint sombra = new Paint(Paint.ANTI_ALIAS_FLAG);
        sombra.setColor(fondo);
        sombra.setShadowLayer((seleccionada ? 5 : 3) * densidad, 0, 2 * densidad,
                Color.argb(seleccionada ? 64 : 36, 0, 0, 0));
        RectF caja = new RectF(chip.getLeft(), chip.getTop(), chip.getRight(), chip.getBottom());
        canvas.drawRoundRect(caja, caja.height() / 2f, caja.height() / 2f, sombra);

        vista.draw(canvas);
        return new Pin(BitmapDescriptorFactory.fromBitmap(bitmap), 0.5f, punta.getBottom() / (float) alto);
    }

    /** Tu ubicación: persona blanca en un círculo brand/primary con borde blanco y un halo suave. Ancla en el centro. */
    static Pin persona(Context context) {
        float d = context.getResources().getDisplayMetrics().density;
        int lado = Math.round(48 * d);
        float centro = lado / 2f;
        Bitmap bitmap = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        int morado = ContextCompat.getColor(context, R.color.brand_primary);

        Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
        pincel.setColor(morado);
        pincel.setAlpha(46);
        canvas.drawCircle(centro, centro, 24 * d, pincel);
        pincel.setColor(ContextCompat.getColor(context, R.color.surface_default));
        pincel.setShadowLayer(3 * d, 0, 1 * d, Color.argb(56, 0, 0, 0));
        canvas.drawCircle(centro, centro, 16 * d, pincel);
        pincel.clearShadowLayer();
        pincel.setColor(morado);
        canvas.drawCircle(centro, centro, 13.5f * d, pincel);

        Drawable icono = ContextCompat.getDrawable(context, R.drawable.ic_persona);
        if (icono != null) {
            icono = icono.mutate();
            icono.setTint(ContextCompat.getColor(context, R.color.brand_on_primary));
            int mitad = Math.round(9 * d);
            icono.setBounds(Math.round(centro) - mitad, Math.round(centro) - mitad,
                    Math.round(centro) + mitad, Math.round(centro) + mitad);
            icono.draw(canvas);
        }
        return new Pin(BitmapDescriptorFactory.fromBitmap(bitmap), 0.5f, 0.5f);
    }
}
