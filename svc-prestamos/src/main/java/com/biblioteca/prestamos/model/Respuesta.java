package com.biblioteca.prestamos.model;

// Envoltorio de la respuesta para mostrar de donde salio el dato y cuanto tardo
public class Respuesta<T> {

    private String fuente;
    private long tiempoMs;
    private T data;

    public Respuesta(String fuente, long tiempoMs, T data) {
        this.fuente = fuente;
        this.tiempoMs = tiempoMs;
        this.data = data;
    }

    public String getFuente() {
        return fuente;
    }

    public long getTiempoMs() {
        return tiempoMs;
    }

    public T getData() {
        return data;
    }
}
