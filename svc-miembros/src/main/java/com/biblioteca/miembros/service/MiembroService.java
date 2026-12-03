package com.biblioteca.miembros.service;

import com.biblioteca.miembros.model.Miembro;
import com.biblioteca.miembros.model.Respuesta;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class MiembroService {

    public static final List<String> TIPOS = List.of("ESTUDIANTE", "DOCENTE", "EXTERNO");

    private static final String PREFIJO = "miembro:";
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy", Locale.ENGLISH);

    // "base de datos" en memoria
    private final Map<String, Miembro> baseDatos = new ConcurrentHashMap<>();
    // contador para generar los ids M001, M002, ...
    private final AtomicInteger secuencia = new AtomicInteger(0);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final long ttl;

    public MiembroService(StringRedisTemplate redis, ObjectMapper mapper,
                          @Value("${cache.ttl}") long ttl) {
        this.redis = redis;
        this.mapper = mapper;
        this.ttl = ttl;
        cargarDatos();
    }

    private void cargarDatos() {
        insertar("Carla Mendoza", "carla.mendoza@uisrael.edu.ec", "ESTUDIANTE", "Mon Jan 12 2026", 1);
        insertar("Luis Andrade", "luis.andrade@uisrael.edu.ec", "DOCENTE", "Tue Feb 03 2026", 1);
        insertar("María Paredes", "maria.paredes@gmail.com", "EXTERNO", "Fri Mar 20 2026", 0);
    }

    private Miembro insertar(String nombre, String email, String tipo, String fecha, int prestamos) {
        String id = String.format("M%03d", secuencia.incrementAndGet());
        Miembro miembro = new Miembro(id, nombre, email, tipo, fecha, prestamos);
        baseDatos.put(id, miembro);
        return miembro;
    }

    public Miembro crear(Miembro datos) {
        return insertar(datos.getNombre(), datos.getEmail(), datos.getTipoMiembro().toUpperCase(),
                LocalDate.now().format(FORMATO), 0);
    }

    public Respuesta<Miembro> buscarPorId(String id) {
        long inicio = System.currentTimeMillis();
        String clave = PREFIJO + id;

        // 1. consultar cache
        String enCache = redis.opsForValue().get(clave);
        if (enCache != null) {
            return new Respuesta<>("CACHE Redis", System.currentTimeMillis() - inicio, desdeJson(enCache));
        }

        // 2. consultar base de datos
        Miembro miembro = consultarBaseDatos(id);
        if (miembro == null) {
            return null;
        }

        // 3. guardar en cache con TTL de 120 s
        redis.opsForValue().set(clave, aJson(miembro), Duration.ofSeconds(ttl));
        return new Respuesta<>("BASE DE DATOS", System.currentTimeMillis() - inicio, miembro);
    }

    private Miembro consultarBaseDatos(String id) {
        try {
            Thread.sleep(80); // latencia simulada de la BD
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return baseDatos.get(id);
    }

    private String aJson(Miembro miembro) {
        try {
            return mapper.writeValueAsString(miembro);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al convertir miembro a JSON", e);
        }
    }

    private Miembro desdeJson(String json) {
        try {
            return mapper.readValue(json, Miembro.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al leer miembro desde cache", e);
        }
    }
}
