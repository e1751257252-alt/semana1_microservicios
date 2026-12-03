package com.biblioteca.prestamos.service;

import com.biblioteca.prestamos.model.Prestamo;
import com.biblioteca.prestamos.model.Respuesta;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PrestamoService {

    public static final String ACTIVO = "ACTIVO";
    public static final String DEVUELTO = "DEVUELTO";
    public static final String ATRASADO = "ATRASADO";

    private static final String PREFIJO = "prestamo:";
    // mismo formato del enunciado: "Fri Jun 05 2026"
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH);

    // "base de datos" en memoria
    private final Map<String, Prestamo> baseDatos = new ConcurrentHashMap<>();

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final long ttl;
    private final int diasPrestamo;

    public PrestamoService(StringRedisTemplate redis, ObjectMapper mapper,
                           @Value("${cache.ttl}") long ttl,
                           @Value("${prestamo.dias}") int diasPrestamo) {
        this.redis = redis;
        this.mapper = mapper;
        this.ttl = ttl;
        this.diasPrestamo = diasPrestamo;
        cargarDatos();
    }

    private void cargarDatos() {
        LocalDate hoy = LocalDate.now();

        Prestamo p1 = new Prestamo();
        p1.setId("PRE-1001");
        p1.setIsbn("978-3-16-148410-0");
        p1.setMiembroId("M001");
        p1.setFechaPrestamo(hoy.minusDays(3).format(FORMATO));
        p1.setFechaDevolucionEstimada(hoy.plusDays(11).format(FORMATO));
        p1.setEstado(ACTIVO);
        baseDatos.put(p1.getId(), p1);

        // este ya se paso de la fecha, deberia salir como ATRASADO
        Prestamo p2 = new Prestamo();
        p2.setId("PRE-1002");
        p2.setIsbn("978-84-376-0494-7");
        p2.setMiembroId("M002");
        p2.setFechaPrestamo(hoy.minusDays(20).format(FORMATO));
        p2.setFechaDevolucionEstimada(hoy.minusDays(6).format(FORMATO));
        p2.setEstado(ACTIVO);
        baseDatos.put(p2.getId(), p2);
    }

    public Prestamo crear(Prestamo datos) {
        LocalDate hoy = LocalDate.now();

        Prestamo prestamo = new Prestamo();
        prestamo.setId("PRE-" + System.currentTimeMillis());
        prestamo.setIsbn(datos.getIsbn());
        prestamo.setMiembroId(datos.getMiembroId());
        prestamo.setFechaPrestamo(hoy.format(FORMATO));
        if (datos.getFechaDevolucionEstimada() != null && !datos.getFechaDevolucionEstimada().isBlank()) {
            prestamo.setFechaDevolucionEstimada(datos.getFechaDevolucionEstimada());
        } else {
            prestamo.setFechaDevolucionEstimada(hoy.plusDays(diasPrestamo).format(FORMATO));
        }
        prestamo.setFechaDevolucionReal(null);
        prestamo.setEstado(ACTIVO);

        baseDatos.put(prestamo.getId(), prestamo);
        return prestamo;
    }

    public Respuesta<Prestamo> buscarPorId(String id) {
        long inicio = System.currentTimeMillis();
        String clave = PREFIJO + id;

        // 1. consultar cache
        String enCache = redis.opsForValue().get(clave);
        if (enCache != null) {
            return new Respuesta<>("CACHE Redis", System.currentTimeMillis() - inicio, desdeJson(enCache));
        }

        // 2. consultar base de datos
        Prestamo prestamo = consultarBaseDatos(id);
        if (prestamo == null) {
            return null;
        }

        // 3. guardar en cache con TTL
        redis.opsForValue().set(clave, aJson(prestamo), Duration.ofSeconds(ttl));
        return new Respuesta<>("BASE DE DATOS", System.currentTimeMillis() - inicio, prestamo);
    }

    // devuelve null si no existe, o el prestamo actualizado
    public Prestamo devolver(String id) {
        Prestamo prestamo = baseDatos.get(id);
        if (prestamo == null) {
            return null;
        }
        if (!DEVUELTO.equals(prestamo.getEstado())) {
            prestamo.setEstado(DEVUELTO);
            prestamo.setFechaDevolucionReal(LocalDate.now().format(FORMATO));
        }
        // invalidamos la cache para que el proximo GET traiga el estado nuevo
        redis.delete(PREFIJO + id);
        return prestamo;
    }

    private Prestamo consultarBaseDatos(String id) {
        try {
            Thread.sleep(80); // latencia simulada de la BD
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Prestamo prestamo = baseDatos.get(id);
        if (prestamo != null) {
            actualizarAtraso(prestamo);
        }
        return prestamo;
    }

    // si sigue activo y ya paso la fecha limite se marca como ATRASADO
    private void actualizarAtraso(Prestamo prestamo) {
        if (!ACTIVO.equals(prestamo.getEstado())) {
            return;
        }
        try {
            LocalDate limite = LocalDate.parse(prestamo.getFechaDevolucionEstimada(), FORMATO);
            if (LocalDate.now().isAfter(limite)) {
                prestamo.setEstado(ATRASADO);
            }
        } catch (DateTimeParseException e) {
            // si la fecha vino en otro formato no se puede calcular, se deja como esta
        }
    }

    private String aJson(Prestamo prestamo) {
        try {
            return mapper.writeValueAsString(prestamo);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al convertir prestamo a JSON", e);
        }
    }

    private Prestamo desdeJson(String json) {
        try {
            return mapper.readValue(json, Prestamo.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al leer prestamo desde cache", e);
        }
    }
}
