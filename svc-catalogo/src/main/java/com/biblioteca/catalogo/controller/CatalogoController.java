package com.biblioteca.catalogo.controller;

import com.biblioteca.catalogo.model.Libro;
import com.biblioteca.catalogo.model.Respuesta;
import com.biblioteca.catalogo.service.LibroService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class CatalogoController {

    private final LibroService libroService;

    public CatalogoController(LibroService libroService) {
        this.libroService = libroService;
    }

    @GetMapping("/libros/{isbn}")
    public ResponseEntity<?> obtenerLibro(@PathVariable String isbn) {
        Respuesta<Libro> respuesta = libroService.buscarPorIsbn(isbn);
        if (respuesta == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "No existe un libro con ISBN " + isbn));
        }
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/libros")
    public ResponseEntity<?> crearLibro(@RequestBody Libro libro) {
        if (libro.getIsbn() == null || libro.getIsbn().isBlank()
                || libro.getTitulo() == null || libro.getTitulo().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "isbn y titulo son obligatorios"));
        }
        if (libroService.existe(libro.getIsbn())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ya existe un libro con ISBN " + libro.getIsbn()));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(libroService.crear(libro));
    }

    @GetMapping("/catalogo/health")
    public Map<String, String> health() {
        return Map.of("servicio", "svc-catalogo", "estado", "UP");
    }
}
