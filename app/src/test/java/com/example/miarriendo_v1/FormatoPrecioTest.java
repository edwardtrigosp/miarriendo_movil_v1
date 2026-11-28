package com.example.miarriendo_v1;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Precios cortos de los pines, precios del filtro y distancias de la hoja del mapa. */
public class FormatoPrecioTest {

    @Test
    public void precioCorto() {
        assertEquals("$1,2 M", Formato.precioCorto(1_200_000));
        assertEquals("$1 M", Formato.precioCorto(1_000_000));
        assertEquals("$850 mil", Formato.precioCorto(850_000));
        assertEquals("$451 mil", Formato.precioCorto(450_500));
        assertEquals("$1 M", Formato.precioCorto(999_600));
        assertEquals("$2 mil", Formato.precioCorto(2_000));
    }

    @Test
    public void precioLargo() {
        assertEquals("$1,2 millones", Formato.precioLargo(1_200_000));
        assertEquals("$1 millón", Formato.precioLargo(1_000_000));
        assertEquals("$2 millones", Formato.precioLargo(2_000_000));
        assertEquals("$800 mil", Formato.precioLargo(800_000));
    }

    @Test
    public void distancia() {
        assertEquals("600 m", Formato.distancia(640));
        assertEquals("100 m", Formato.distancia(20));
        assertEquals("1,5 km", Formato.distancia(1_520));
        assertEquals("2 km", Formato.distancia(2_010));
    }
}
