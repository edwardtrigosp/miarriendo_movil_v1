package com.example.miarriendo_v1;

import android.app.Activity;
import android.app.Application;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;

/**
 * La app solo funciona con internet: vigila la red y, mientras no haya, cubre la pantalla visible con
 * {@link SinConexionDialog}. Al volver la red se quita sola.
 */
public class MiArriendoApp extends Application implements Application.ActivityLifecycleCallbacks {

    /** Margen antes de avisar, para que no parpadee al cambiar de Wi-Fi a datos. */
    private static final long ESPERA_CAMBIO_MS = 1000;
    /** En el splash se deja terminar la animación del logo. */
    private static final long ESPERA_SPLASH_MS = 1500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable avisar = this::mostrarAviso;
    private Activity visible;
    private SinConexionDialog aviso;

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(
                new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onCapabilitiesChanged(@NonNull Network red, @NonNull NetworkCapabilities datos) {
                        revisar(ESPERA_CAMBIO_MS);
                    }

                    @Override
                    public void onLost(@NonNull Network red) {
                        // En el siguiente ciclo, cuando la red activa ya está actualizada.
                        handler.post(() -> revisar(ESPERA_CAMBIO_MS));
                    }
                }, handler);
    }

    private void revisar(long espera) {
        if (visible == null) {
            return;
        }
        if (Conexion.hayInternet(this)) {
            quitarAviso();
        } else if (aviso == null && !handler.hasCallbacks(avisar)) {
            handler.postDelayed(avisar, espera);
        }
    }

    private void mostrarAviso() {
        if (visible == null || visible.isFinishing() || aviso != null || Conexion.hayInternet(this)) {
            return;
        }
        SinConexionDialog nuevo = new SinConexionDialog(visible);
        nuevo.setOnDismissListener(d -> {
            if (aviso == nuevo) {
                aviso = null;
            }
        });
        aviso = nuevo;
        nuevo.show();
    }

    private void quitarAviso() {
        handler.removeCallbacks(avisar);
        if (aviso != null) {
            SinConexionDialog actual = aviso;
            aviso = null;
            actual.dismiss();
        }
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        visible = activity;
        Avisos.mostrarPendiente(activity);
        revisar(activity instanceof SplashActivity ? ESPERA_SPLASH_MS : 0);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (visible == activity) {
            quitarAviso();
            visible = null;
        }
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        ocultarIconosDeCampos(activity.getWindow().getDecorView());
    }

    /**
     * El ícono de inicio de los TextInputLayout es un botón sin nombre ni acción: se saca de TalkBack y del
     * foco del teclado (el campo ya se anuncia con su etiqueta).
     */
    private static void ocultarIconosDeCampos(View vista) {
        if (vista.getId() == com.google.android.material.R.id.text_input_start_icon) {
            vista.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            vista.setFocusable(false);
        } else if (vista instanceof ViewGroup) {
            ViewGroup grupo = (ViewGroup) vista;
            for (int i = 0; i < grupo.getChildCount(); i++) {
                ocultarIconosDeCampos(grupo.getChildAt(i));
            }
        }
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
