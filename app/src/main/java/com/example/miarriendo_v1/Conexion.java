package com.example.miarriendo_v1;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/** Estado de la red del teléfono. */
final class Conexion {

    private Conexion() {
    }

    /** Hay una red activa y Android comprobó que sale a internet (un Wi-Fi sin salida no cuenta). */
    static boolean hayInternet(Context context) {
        ConnectivityManager redes = context.getSystemService(ConnectivityManager.class);
        Network activa = redes.getActiveNetwork();
        NetworkCapabilities red = activa == null ? null : redes.getNetworkCapabilities(activa);
        return red != null
                && red.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && red.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
}
