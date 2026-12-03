package com.biblioteca.catalogo.service;

import com.biblioteca.catalogo.model.Libro;
import com.biblioteca.catalogo.model.Respuesta;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LibroService {

    private static final String PREFIJO = "libro:";

    // Simulamos la base de datos con un mapa en memoria
    private final Map<String, Libro> baseDatos = new ConcurrentHashMap<>();

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final long ttl;

    public LibroService(StringRedisTemplate redis, ObjectMapper mapper,
                        @Value("${cache.ttl}") long ttl) {
        this.redis = redis;
        this.mapper = mapper;
        this.ttl = ttl;
        cargarDatos();
    }

    private void cargarDatos() {
        guardarEnBd(new Libro("978-3-16-148410-0", "Cien Años de Soledad", "Gabriel García Márquez",
                "Realismo mágico", 1967, 5, 3));
        guardarEnBd(new Libro("978-0-14-303943-3", "El Principito", "Antoine de Saint-Exupéry",
                "Fábula", 1943, 4, 4));
        guardarEnBd(new Libro("978-84-376-0494-7", "Don Quijote de la Mancha", "Miguel de Cervantes",
                "Novela", 1605, 3, 0));
        guardarEnBd(new Libro("978-9978-67-142-5", "Huasipungo", "Jorge Icaza",
                "Indigenismo", 1934, 2, 1));
    }

    private void guardarEnBd(Libro libro) {
        baseDatos.put(libro.getIsbn(), libro);
    }

    public Respuesta<Libro> buscarPorIsbn(String isbn) {
        long inicio = System.currentTimeMillis();
        String clave = PREFIJO + isbn;

        // 1. Primero se consulta la cache
        String enCache = redis.opsForValue().get(clave);
        if (enCache != null) {
            Libro libro = desdeJson(enCache);
            return new Respuesta<>("CACHE Redis", System.currentTimeMillis() - inicio, libro);
        }

        // 2. Si no esta en cache se va a la "base de datos" (consulta lenta)
        Libro libro = consultarBaseDatos(isbn);
        if (libro == null) {
            return null;
        }

        // 3. Se guarda en cache con su TTL
        redis.opsForValue().set(clave, aJson(libro), Duration.ofSeconds(ttl));
        return new Respuesta<>("BASE DE DATOS", System.currentTimeMillis() - inicio, libro);
    }

    public Libro crear(Libro libro) {
        if (libro.getCopiasDisponibles() == null) {
            libro.setCopiasDisponibles(libro.getCopiasTotales());
        }
        libro.setDisponible(libro.getCopiasDisponibles() != null && libro.getCopiasDisponibles() > 0);
        guardarEnBd(libro);
        // si existia algo viejo en cache lo borramos para no devolver datos desactualizados
        redis.delete(PREFIJO + libro.getIsbn());
        return libro;
    }

    public boolean existe(String isbn) {
        return baseDatos.containsKey(isbn);
    }

    private Libro consultarBaseDatos(String isbn) {
        try {
            Thread.sleep(80); // simula la latencia de una consulta a BD
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return baseDatos.get(isbn);
    }

    private String aJson(Libro libro) {
        try {
            return mapper.writeValueAsString(libro);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al convertir libro a JSON", e);
        }
    }

    private Libro desdeJson(String json) {
        try {
            return mapper.readValue(json, Libro.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error al leer libro desde cache", e);
        }
    }
}
